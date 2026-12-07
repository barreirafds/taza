package app.taza.billing;

import app.taza.audit.AuditService;
import app.taza.common.Json;
import app.taza.config.TazaProperties;
import app.taza.domain.BillingEventEntity;
import app.taza.domain.BusinessEntity;
import app.taza.domain.Enums.BillingEventStatus;
import app.taza.domain.Enums.BillingInterval;
import app.taza.domain.Enums.SubscriptionStatus;
import app.taza.domain.InvoiceEntity;
import app.taza.domain.NotificationEntity;
import app.taza.domain.SubscriptionEntity;
import app.taza.domain.SubscriptionPlanEntity;
import app.taza.repo.BillingEventRepository;
import app.taza.repo.BusinessRepository;
import app.taza.repo.InvoiceRepository;
import app.taza.repo.MembershipRepository;
import app.taza.repo.NotificationRepository;
import app.taza.repo.SubscriptionPlanRepository;
import app.taza.repo.SubscriptionRepository;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Service
public class BillingSyncService {

    private static final Logger log = LoggerFactory.getLogger(BillingSyncService.class);

    private final SubscriptionRepository subscriptions;
    private final SubscriptionPlanRepository plans;
    private final InvoiceRepository invoices;
    private final BillingEventRepository billingEvents;
    private final BusinessRepository businesses;
    private final NotificationRepository notifications;
    private final MembershipRepository memberships;
    private final AuditService audit;
    private final TazaProperties properties;

    public BillingSyncService(
            SubscriptionRepository subscriptions,
            SubscriptionPlanRepository plans,
            InvoiceRepository invoices,
            BillingEventRepository billingEvents,
            BusinessRepository businesses,
            NotificationRepository notifications,
            MembershipRepository memberships,
            AuditService audit,
            TazaProperties properties) {
        this.subscriptions = subscriptions;
        this.plans = plans;
        this.invoices = invoices;
        this.billingEvents = billingEvents;
        this.businesses = businesses;
        this.notifications = notifications;
        this.memberships = memberships;
        this.audit = audit;
        this.properties = properties;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public BillingEventEntity recordIncoming(String eventId, String type, Instant created, String payload) {
        return billingEvents.findByStripeEventId(eventId).orElseGet(() -> {
            BillingEventEntity row = new BillingEventEntity();
            row.setStripeEventId(eventId);
            row.setEventType(type);
            row.setProviderCreatedAt(created);
            row.setPayload(payload);
            row.setStatus(BillingEventStatus.PROCESSING);
            row.setAttemptCount(0);
            return billingEvents.saveAndFlush(row);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markEvent(UUID id, BillingEventStatus status, String error) {
        BillingEventEntity row = billingEvents.findById(id).orElseThrow();
        row.setAttemptCount(row.getAttemptCount() + 1);
        row.setStatus(status);
        row.setErrorMessage(error == null ? null : error.substring(0, Math.min(error.length(), 2000)));
        if (status == BillingEventStatus.PROCESSED || status == BillingEventStatus.IGNORED) {
            row.setProcessedAt(Instant.now());
        }
    }

    @Transactional
    public boolean applySnapshot(UUID businessId, SubscriptionSnapshot snapshot) {
        SubscriptionEntity subscription = subscriptions.findByBusinessId(businessId).orElseThrow();
        if (subscription.getProviderUpdatedAt() != null
                && snapshot.providerUpdatedAt() != null
                && snapshot.providerUpdatedAt().isBefore(subscription.getProviderUpdatedAt())) {
            return false;
        }
        subscription.setStripeSubscriptionId(snapshot.subscriptionId());
        subscription.setStripeCustomerId(snapshot.customerId());
        subscription.setStripePriceId(snapshot.priceId());
        subscription.setProviderStatus(snapshot.status());
        subscription.setProviderUpdatedAt(snapshot.providerUpdatedAt());
        subscription.setCurrentPeriodStart(snapshot.periodStart());
        subscription.setCurrentPeriodEnd(snapshot.periodEnd());
        subscription.setTrialEnd(snapshot.trialEnd() != null ? snapshot.trialEnd() : subscription.getTrialEnd());
        subscription.setCancelAtPeriodEnd(snapshot.cancelAtPeriodEnd());
        if ("canceled".equals(snapshot.status())) {
            subscription.setCanceledAt(snapshot.providerUpdatedAt());
        }
        properties.stripe().planForPrice(snapshot.priceId()).ifPresent(price -> {
            plans.findByCode(price.planCode()).ifPresent(plan -> {
                if (!plan.getId().equals(subscription.getPlanId())) {
                    subscription.setPlanId(plan.getId());
                    subscription.setPendingPlanId(null);
                    subscription.setPendingInterval(null);
                }
                subscription.setBillingInterval(BillingInterval.valueOf(price.interval()));
            });
        });
        subscription.setStatus(mapStatus(snapshot.status(), subscription));
        if ("active".equals(snapshot.status()) && subscription.getActivatedAt() == null && !subscription.isRenewalPaymentOutstanding()) {
            subscription.setActivatedAt(snapshot.providerUpdatedAt());
        }
        businesses.findById(businessId).ifPresent(business -> {
            if (snapshot.customerId() != null) {
                business.setStripeCustomerId(snapshot.customerId());
            }
        });
        return true;
    }

    @Transactional
    public void markRenewalPaid(String customerId, String subscriptionId, JsonNode invoice) {
        SubscriptionEntity subscription = findByProvider(customerId, subscriptionId);
        if (subscription == null) {
            log.info("Ignoring invoice for unknown Stripe customer {}", customerId);
            return;
        }
        subscription.setRenewalPaymentOutstanding(false);
        if (subscription.getStatus() == SubscriptionStatus.PAST_DUE || subscription.getStatus() == SubscriptionStatus.UNPAID || subscription.getStatus() == SubscriptionStatus.INCOMPLETE) {
            subscription.setStatus(SubscriptionStatus.ACTIVE);
            subscription.setProviderStatus("active");
        }
        if (subscription.getActivatedAt() == null) {
            subscription.setActivatedAt(Instant.now());
        }
        upsertInvoice(subscription.getBusinessId(), invoice);
        notifyOwners(subscription.getBusinessId(), "Payment received", "The subscription payment succeeded and loyalty operations are available.");
    }

    @Transactional
    public void markRenewalFailed(String customerId, String subscriptionId, JsonNode invoice) {
        SubscriptionEntity subscription = findByProvider(customerId, subscriptionId);
        if (subscription == null) {
            return;
        }
        subscription.setRenewalPaymentOutstanding(true);
        if (subscription.getStatus() == SubscriptionStatus.ACTIVE || subscription.getStatus() == SubscriptionStatus.TRIALING) {
            subscription.setStatus(SubscriptionStatus.PAST_DUE);
            subscription.setProviderStatus("past_due");
        }
        upsertInvoice(subscription.getBusinessId(), invoice);
        notifyOwners(subscription.getBusinessId(), "Payment failed", "Loyalty operations are paused until the renewal payment succeeds. Billing stays available to the owner.");
        audit.record(subscription.getBusinessId(), null, "PAYMENT_FAILED", "subscription", subscription.getId().toString(), Map.of());
    }

    @Transactional
    public void rememberActionRequired(String customerId, String subscriptionId) {
        SubscriptionEntity subscription = findByProvider(customerId, subscriptionId);
        if (subscription == null) {
            return;
        }
        subscription.setRenewalPaymentOutstanding(true);
        subscription.setStatus(SubscriptionStatus.PAST_DUE);
        notifyOwners(subscription.getBusinessId(), "Payment needs confirmation", "A renewal payment needs authentication. Loyalty operations stay paused until it succeeds.");
    }

    private SubscriptionEntity findByProvider(String customerId, String subscriptionId) {
        if (subscriptionId != null && !subscriptionId.isBlank()) {
            SubscriptionEntity bySubscription = subscriptions.findByStripeSubscriptionId(subscriptionId).orElse(null);
            if (bySubscription != null) {
                return bySubscription;
            }
        }
        if (customerId != null) {
            return subscriptions.findByStripeCustomerId(customerId).orElse(null);
        }
        return null;
    }

    private void upsertInvoice(UUID businessId, JsonNode invoice) {
        if (invoice == null || invoice.path("id").isMissingNode()) {
            return;
        }
        String id = invoice.path("id").asString();
        InvoiceEntity row = invoices.findByStripeInvoiceId(id).orElseGet(InvoiceEntity::new);
        row.setBusinessId(businessId);
        row.setStripeInvoiceId(id);
        row.setStatus(invoice.path("status").asString("open"));
        row.setAmountDueMinor(invoice.path("amount_due").asLong(0));
        row.setAmountPaidMinor(invoice.path("amount_paid").asLong(0));
        row.setCurrency(invoice.path("currency").asString("eur").toUpperCase());
        row.setHostedInvoiceUrl(text(invoice, "hosted_invoice_url"));
        row.setInvoicePdf(text(invoice, "invoice_pdf"));
        row.setPeriodStart(epoch(invoice.path("period_start")));
        row.setPeriodEnd(epoch(invoice.path("period_end")));
        invoices.save(row);
    }

    private void notifyOwners(UUID businessId, String title, String body) {
        memberships.findByBusinessIdOrderByCreatedAtAsc(businessId).stream()
                .filter(membership -> membership.getRole() == app.taza.domain.Enums.MembershipRole.BUSINESS_OWNER)
                .forEach(membership -> {
                    NotificationEntity notification = new NotificationEntity();
                    notification.setBusinessId(businessId);
                    notification.setUserId(membership.getUserId());
                    notification.setTitle(title);
                    notification.setBody(body);
                    notifications.save(notification);
                });
    }

    private SubscriptionStatus mapStatus(String stripeStatus, SubscriptionEntity current) {
        if (stripeStatus == null) {
            return current.getStatus();
        }
        return switch (stripeStatus) {
            case "trialing" -> SubscriptionStatus.TRIALING;
            case "active" -> current.isRenewalPaymentOutstanding() ? SubscriptionStatus.PAST_DUE : SubscriptionStatus.ACTIVE;
            case "past_due" -> SubscriptionStatus.PAST_DUE;
            case "unpaid" -> SubscriptionStatus.UNPAID;
            case "canceled" -> SubscriptionStatus.CANCELED;
            case "incomplete" -> SubscriptionStatus.INCOMPLETE;
            case "incomplete_expired" -> SubscriptionStatus.INCOMPLETE_EXPIRED;
            case "paused" -> SubscriptionStatus.PAUSED;
            default -> current.getStatus();
        };
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asString();
    }

    private static Instant epoch(JsonNode node) {
        if (node == null || node.isNull() || node.asLong(0) == 0) {
            return null;
        }
        return Instant.ofEpochSecond(node.asLong());
    }

    public SubscriptionPlanEntity planOrThrow(String code) {
        return plans.findByCode(code).orElseThrow();
    }

    @Transactional
    public void notifyTrialEnding(String customerId) {
        SubscriptionEntity subscription = subscriptions.findByStripeCustomerId(customerId).orElse(null);
        if (subscription == null) {
            return;
        }
        notifyOwners(subscription.getBusinessId(), "Trial ending soon", "The trial is ending. Add a payment method to keep loyalty operations available.");
    }

    public record SubscriptionSnapshot(
            String subscriptionId,
            String customerId,
            String status,
            String priceId,
            Instant periodStart,
            Instant periodEnd,
            Instant trialEnd,
            boolean cancelAtPeriodEnd,
            Instant providerUpdatedAt) {}
}
