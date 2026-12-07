package app.taza.billing;

import app.taza.billing.BillingSyncService.SubscriptionSnapshot;
import app.taza.common.Json;
import app.taza.domain.BillingEventEntity;
import app.taza.domain.Enums.BillingEventStatus;
import app.taza.domain.SubscriptionEntity;
import app.taza.repo.SubscriptionRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
public class StripeWebhookController {

    private static final Logger log = LoggerFactory.getLogger(StripeWebhookController.class);

    private final StripeBillingGateway gateway;
    private final BillingSyncService sync;
    private final SubscriptionRepository subscriptions;

    public StripeWebhookController(StripeBillingGateway gateway, BillingSyncService sync, SubscriptionRepository subscriptions) {
        this.gateway = gateway;
        this.sync = sync;
        this.subscriptions = subscriptions;
    }

    @PostMapping("/api/v1/webhooks/stripe")
    public ResponseEntity<Void> handle(HttpServletRequest request) throws java.io.IOException {
        String payload = new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        gateway.verify(payload, request.getHeader("Stripe-Signature"));
        JsonNode root = Json.read(payload);
        String eventId = root.path("id").asString();
        String type = root.path("type").asString();
        Instant created = Instant.ofEpochSecond(root.path("created").asLong(0));
        BillingEventEntity stored = sync.recordIncoming(eventId, type, created, payload);
        if (stored.getStatus() == BillingEventStatus.PROCESSED || stored.getStatus() == BillingEventStatus.IGNORED) {
            return ResponseEntity.ok().build();
        }
        try {
            boolean ignored = dispatch(type, root.path("data").path("object"), created);
            sync.markEvent(stored.getId(), ignored ? BillingEventStatus.IGNORED : BillingEventStatus.PROCESSED, null);
            return ResponseEntity.ok().build();
        } catch (RuntimeException exception) {
            log.warn("Stripe webhook {} failed: {}", eventId, exception.getMessage());
            sync.markEvent(stored.getId(), BillingEventStatus.FAILED, exception.getMessage());
            throw exception;
        }
    }

    private boolean dispatch(String type, JsonNode object, Instant created) {
        return switch (type) {
            case "checkout.session.completed", "checkout.session.async_payment_succeeded" -> {
                onCheckout(object);
                yield false;
            }
            case "checkout.session.async_payment_failed" -> false;
            case "customer.subscription.created", "customer.subscription.updated", "customer.subscription.deleted",
                    "customer.subscription.paused", "customer.subscription.resumed" -> !onSubscription(object, created);
            case "customer.subscription.trial_will_end" -> {
                sync.notifyTrialEnding(object.path("customer").asString(null));
                yield false;
            }
            case "invoice.paid" -> {
                sync.markRenewalPaid(object.path("customer").asString(null), subscriptionId(object), object);
                yield false;
            }
            case "invoice.payment_failed" -> {
                sync.markRenewalFailed(object.path("customer").asString(null), subscriptionId(object), object);
                yield false;
            }
            case "invoice.payment_action_required" -> {
                sync.rememberActionRequired(object.path("customer").asString(null), subscriptionId(object));
                yield false;
            }
            default -> true;
        };
    }

    private void onCheckout(JsonNode session) {
        String business = session.path("metadata").path("business_id").asString(null);
        if (business == null || business.isBlank()) {
            business = session.path("client_reference_id").asString(null);
        }
        String subscriptionId = session.path("subscription").asString(null);
        if (business == null || subscriptionId == null || gateway.mock()) {
            return;
        }
        SubscriptionSnapshot snapshot = gateway.retrieve(subscriptionId);
        sync.applySnapshot(UUID.fromString(business), snapshot);
    }

    private boolean onSubscription(JsonNode object, Instant created) {
        SubscriptionEntity subscription = subscriptions.findByStripeSubscriptionId(object.path("id").asString()).orElse(null);
        if (subscription == null) {
            subscription = subscriptions.findByStripeCustomerId(object.path("customer").asString(null)).orElse(null);
        }
        if (subscription == null) {
            return false;
        }
        JsonNode item = object.path("items").path("data").isArray() && !object.path("items").path("data").isEmpty()
                ? object.path("items").path("data").get(0)
                : null;
        String priceId = item == null ? null : item.path("price").path("id").asString(null);
        Instant periodStart = firstInstant(item == null ? null : item.get("current_period_start"), object.get("current_period_start"));
        Instant periodEnd = firstInstant(item == null ? null : item.get("current_period_end"), object.get("current_period_end"));
        SubscriptionSnapshot snapshot = new SubscriptionSnapshot(
                object.path("id").asString(),
                object.path("customer").asString(null),
                object.path("status").asString(null),
                priceId,
                periodStart,
                periodEnd,
                epoch(object.get("trial_end")),
                object.path("cancel_at_period_end").asBoolean(false),
                created);
        return sync.applySnapshot(subscription.getBusinessId(), snapshot);
    }

    private static String subscriptionId(JsonNode invoice) {
        String direct = invoice.path("subscription").asString(null);
        if (direct != null && !direct.isBlank()) {
            return direct;
        }
        return invoice.path("parent").path("subscription_details").path("subscription").asString(null);
    }

    private static Instant firstInstant(JsonNode preferred, JsonNode fallback) {
        Instant value = epoch(preferred);
        return value != null ? value : epoch(fallback);
    }

    private static Instant epoch(JsonNode node) {
        if (node == null || node.isNull() || node.asLong(0) == 0) {
            return null;
        }
        return Instant.ofEpochSecond(node.asLong());
    }
}
