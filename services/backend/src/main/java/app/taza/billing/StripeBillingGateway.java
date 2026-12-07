package app.taza.billing;

import app.taza.billing.BillingSyncService.SubscriptionSnapshot;
import app.taza.common.ApiException;
import app.taza.config.TazaProperties;
import app.taza.domain.BusinessEntity;
import com.stripe.StripeClient;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Customer;
import com.stripe.model.Subscription;
import com.stripe.model.SubscriptionItem;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.param.CustomerCreateParams;
import com.stripe.param.CustomerUpdateParams;
import com.stripe.param.SubscriptionScheduleCreateParams;
import com.stripe.param.SubscriptionScheduleUpdateParams;
import com.stripe.param.SubscriptionUpdateParams;
import com.stripe.param.checkout.SessionCreateParams;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class StripeBillingGateway {

    private final TazaProperties properties;

    public StripeBillingGateway(TazaProperties properties) {
        this.properties = properties;
    }

    public boolean mock() {
        return !properties.stripe().credentialsPresent();
    }

    public String ensureCustomer(BusinessEntity business, String email) {
        if (mock()) {
            return business.getStripeCustomerId() != null ? business.getStripeCustomerId() : "cus_mock_" + business.getId();
        }
        try {
            StripeClient client = client();
            if (business.getStripeCustomerId() != null && !business.getStripeCustomerId().startsWith("cus_mock_")) {
                return business.getStripeCustomerId();
            }
            Customer customer = client.customers().create(CustomerCreateParams.builder()
                    .setEmail(email)
                    .setName(business.getLegalName() != null ? business.getLegalName() : business.getName())
                    .putMetadata("business_id", business.getId().toString())
                    .build());
            return customer.getId();
        } catch (StripeException exception) {
            throw billingError(exception);
        }
    }

    public void updateCustomer(String customerId, String email, String name, String taxId) {
        if (mock() || customerId == null || customerId.startsWith("cus_mock_")) {
            return;
        }
        try {
            CustomerUpdateParams.Builder builder = CustomerUpdateParams.builder().setEmail(email).setName(name);
            if (taxId != null && !taxId.isBlank()) {
                builder.putMetadata("tax_id", taxId);
            }
            client().customers().update(customerId, builder.build());
        } catch (StripeException exception) {
            throw billingError(exception);
        }
    }

    public Session startCheckout(String customerId, String priceId, String businessId, String planCode, String interval, String promotionCode) {
        if (mock()) {
            throw new IllegalStateException("Checkout sessions are local in mock mode.");
        }
        try {
            SessionCreateParams.Builder builder = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.SUBSCRIPTION)
                    .setCustomer(customerId)
                    .setClientReferenceId(businessId)
                    .setSuccessUrl(properties.stripe().successUrl() + "?session_id={CHECKOUT_SESSION_ID}")
                    .setCancelUrl(properties.stripe().cancelUrl())
                    .putMetadata("business_id", businessId)
                    .putMetadata("plan_code", planCode)
                    .putMetadata("interval", interval)
                    .addLineItem(SessionCreateParams.LineItem.builder().setPrice(priceId).setQuantity(1L).build())
                    .setTaxIdCollection(SessionCreateParams.TaxIdCollection.builder().setEnabled(true).build());
            if (promotionCode != null && !promotionCode.isBlank()) {
                builder.addDiscount(SessionCreateParams.Discount.builder().setPromotionCode(promotionCode).build());
            } else {
                builder.setAllowPromotionCodes(true);
            }
            return client().checkout().sessions().create(builder.build());
        } catch (StripeException exception) {
            throw billingError(exception);
        }
    }

    public String startPortal(String customerId) {
        if (mock()) {
            return properties.stripe().portalReturnUrl();
        }
        try {
            var session = client().billingPortal().sessions().create(
                    com.stripe.param.billingportal.SessionCreateParams.builder()
                            .setCustomer(customerId)
                            .setReturnUrl(properties.stripe().portalReturnUrl())
                            .build());
            return session.getUrl();
        } catch (StripeException exception) {
            throw billingError(exception);
        }
    }

    public SubscriptionSnapshot updatePrice(String subscriptionId, String priceId) {
        try {
            Subscription current = client().subscriptions().retrieve(subscriptionId);
            SubscriptionItem item = current.getItems().getData().getFirst();
            Subscription updated = client().subscriptions().update(subscriptionId, SubscriptionUpdateParams.builder()
                    .addItem(SubscriptionUpdateParams.Item.builder().setId(item.getId()).setPrice(priceId).build())
                    .setProrationBehavior(SubscriptionUpdateParams.ProrationBehavior.ALWAYS_INVOICE)
                    .setPaymentBehavior(SubscriptionUpdateParams.PaymentBehavior.PENDING_IF_INCOMPLETE)
                    .build());
            return snapshot(updated, Instant.now());
        } catch (StripeException exception) {
            throw billingError(exception);
        }
    }

    public void schedulePriceAtPeriodEnd(String subscriptionId, String newPriceId) {
        try {
            Subscription current = client().subscriptions().retrieve(subscriptionId);
            SubscriptionItem item = current.getItems().getData().getFirst();
            long periodStart = item.getCurrentPeriodStart();
            long periodEnd = item.getCurrentPeriodEnd();
            var schedule = client().subscriptionSchedules().create(SubscriptionScheduleCreateParams.builder()
                    .setFromSubscription(subscriptionId)
                    .build());
            client().subscriptionSchedules().update(schedule.getId(), SubscriptionScheduleUpdateParams.builder()
                    .setEndBehavior(SubscriptionScheduleUpdateParams.EndBehavior.RELEASE)
                    .addPhase(SubscriptionScheduleUpdateParams.Phase.builder()
                            .setStartDate(periodStart)
                            .setEndDate(periodEnd)
                            .addItem(SubscriptionScheduleUpdateParams.Phase.Item.builder()
                                    .setPrice(item.getPrice().getId())
                                    .setQuantity(1L)
                                    .build())
                            .build())
                    .addPhase(SubscriptionScheduleUpdateParams.Phase.builder()
                            .setStartDate(periodEnd)
                            .addItem(SubscriptionScheduleUpdateParams.Phase.Item.builder()
                                    .setPrice(newPriceId)
                                    .setQuantity(1L)
                                    .build())
                            .setProrationBehavior(SubscriptionScheduleUpdateParams.Phase.ProrationBehavior.NONE)
                            .build())
                    .build());
        } catch (StripeException exception) {
            throw billingError(exception);
        }
    }

    public SubscriptionSnapshot setCancelAtPeriodEnd(String subscriptionId, boolean cancel) {
        try {
            Subscription updated = client().subscriptions().update(subscriptionId, SubscriptionUpdateParams.builder()
                    .setCancelAtPeriodEnd(cancel)
                    .build());
            return snapshot(updated, Instant.now());
        } catch (StripeException exception) {
            throw billingError(exception);
        }
    }

    public SubscriptionSnapshot retrieve(String subscriptionId) {
        try {
            return snapshot(client().subscriptions().retrieve(subscriptionId), Instant.now());
        } catch (StripeException exception) {
            throw billingError(exception);
        }
    }

    public String verify(String payload, String signature) {
        String secret = properties.stripe().webhookSecret();
        if (secret == null || secret.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "WEBHOOK_NOT_CONFIGURED", "Stripe webhook signing secret is not configured.");
        }
        try {
            return Webhook.constructEvent(payload, signature, secret).getId();
        } catch (SignatureVerificationException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SIGNATURE", "Stripe webhook signature could not be verified.");
        }
    }

    private SubscriptionSnapshot snapshot(Subscription subscription, Instant updatedAt) {
        SubscriptionItem item = subscription.getItems().getData().getFirst();
        return new SubscriptionSnapshot(
                subscription.getId(),
                subscription.getCustomer(),
                subscription.getStatus(),
                item.getPrice().getId(),
                epoch(item.getCurrentPeriodStart()),
                epoch(item.getCurrentPeriodEnd()),
                epoch(subscription.getTrialEnd()),
                Boolean.TRUE.equals(subscription.getCancelAtPeriodEnd()),
                updatedAt);
    }

    private StripeClient client() {
        return new StripeClient(properties.stripe().secretKey());
    }

    private static Instant epoch(Long seconds) {
        return seconds == null ? null : Instant.ofEpochSecond(seconds);
    }

    private static ApiException billingError(StripeException exception) {
        return new ApiException(HttpStatus.BAD_GATEWAY, "STRIPE_ERROR", "Stripe could not complete the billing request.");
    }
}
