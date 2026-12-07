package app.taza.billing;

import app.taza.common.ApiException;
import app.taza.domain.Enums.SubscriptionStatus;
import app.taza.domain.SubscriptionEntity;
import app.taza.repo.SubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class SubscriptionAccessService {

    private final SubscriptionRepository subscriptions;
    private final Clock clock;

    public SubscriptionAccessService(SubscriptionRepository subscriptions, Clock clock) {
        this.subscriptions = subscriptions;
        this.clock = clock;
    }

    public Decision evaluate(UUID businessId) {
        return evaluate(subscriptions.findByBusinessId(businessId).orElse(null), clock.instant());
    }

    public Decision evaluate(SubscriptionEntity subscription, Instant now) {
        if (subscription == null) {
            return new Decision(false, "NONE", "NO_SUBSCRIPTION", "This business does not have a subscription.");
        }
        if (subscription.getManualOverrideUntil() != null
                && subscription.getManualOverridePlanId() != null
                && subscription.getManualOverrideUntil().isAfter(now)) {
            return new Decision(true, "MANUAL_OVERRIDE", subscription.getStatus().name(), "A time-limited administrator override is active. Stripe status is unchanged.");
        }
        if (subscription.isRenewalPaymentOutstanding()) {
            return new Decision(false, "BILLING", "RENEWAL_PAYMENT_OUTSTANDING", "A renewal payment is outstanding. Loyalty operations are paused until it succeeds.");
        }
        return switch (subscription.getStatus()) {
            case TRIALING -> subscription.getTrialEnd() != null && now.isBefore(subscription.getTrialEnd())
                    ? new Decision(true, "TRIAL", "TRIALING", "Trial access is active.")
                    : new Decision(false, "BILLING", "TRIAL_ENDED", "The trial has ended.");
            case ACTIVE -> new Decision(true, "STRIPE", "ACTIVE", "Paid access is active.");
            case CANCELED -> subscription.getCurrentPeriodEnd() != null && now.isBefore(subscription.getCurrentPeriodEnd())
                    ? new Decision(true, "STRIPE", "CANCELED_PERIOD_OPEN", "Access continues until the paid period ends.")
                    : new Decision(false, "BILLING", "CANCELED", "The paid period has ended.");
            case PAST_DUE -> denied("PAST_DUE", "The latest renewal payment failed.");
            case UNPAID -> denied("UNPAID", "The subscription is unpaid.");
            case INCOMPLETE -> denied("INCOMPLETE", "The first payment has not completed.");
            case INCOMPLETE_EXPIRED -> denied("INCOMPLETE_EXPIRED", "The payment window expired.");
            case PAUSED -> denied("PAUSED", "The subscription is paused.");
        };
    }

    public void requireLoyalty(UUID businessId) {
        Decision decision = evaluate(businessId);
        if (!decision.loyaltyOperationsAllowed()) {
            throw new ApiException(org.springframework.http.HttpStatus.FORBIDDEN, "SUBSCRIPTION_INACTIVE", decision.message(),
                    java.util.Map.of("status", decision.status()));
        }
    }

    private Decision denied(String status, String message) {
        return new Decision(false, "BILLING", status, message);
    }

    public record Decision(boolean loyaltyOperationsAllowed, String accessSource, String status, String message) {}
}
