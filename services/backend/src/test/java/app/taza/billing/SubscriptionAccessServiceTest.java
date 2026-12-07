package app.taza.billing;

import static org.assertj.core.api.Assertions.assertThat;

import app.taza.domain.Enums.SubscriptionStatus;
import app.taza.domain.SubscriptionEntity;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SubscriptionAccessServiceTest {

    private final SubscriptionAccessService access = new SubscriptionAccessService(null, java.time.Clock.systemUTC());
    private final Instant now = Instant.parse("2026-06-01T12:00:00Z");

    @Test
    void activePaidSubscriptionAllowsLoyalty() {
        assertThat(access.evaluate(subscription(SubscriptionStatus.ACTIVE, false), now).loyaltyOperationsAllowed()).isTrue();
    }

    @Test
    void outstandingRenewalBlocksEvenWhenStatusLooksActive() {
        SubscriptionEntity subscription = subscription(SubscriptionStatus.ACTIVE, true);
        assertThat(access.evaluate(subscription, now).loyaltyOperationsAllowed()).isFalse();
        assertThat(access.evaluate(subscription, now).status()).isEqualTo("RENEWAL_PAYMENT_OUTSTANDING");
    }

    @Test
    void trialAllowsUntilTheTrialEnds() {
        SubscriptionEntity subscription = subscription(SubscriptionStatus.TRIALING, false);
        subscription.setTrialEnd(now.plusSeconds(60));
        assertThat(access.evaluate(subscription, now).loyaltyOperationsAllowed()).isTrue();
        subscription.setTrialEnd(now.minusSeconds(60));
        assertThat(access.evaluate(subscription, now).loyaltyOperationsAllowed()).isFalse();
    }

    @Test
    void canceledAllowsOnlyUntilThePaidPeriodEnds() {
        SubscriptionEntity subscription = subscription(SubscriptionStatus.CANCELED, false);
        subscription.setCurrentPeriodEnd(now.plusSeconds(60));
        assertThat(access.evaluate(subscription, now).loyaltyOperationsAllowed()).isTrue();
        subscription.setCurrentPeriodEnd(now.minusSeconds(60));
        assertThat(access.evaluate(subscription, now).loyaltyOperationsAllowed()).isFalse();
    }

    @Test
    void suspendedStatusesBlockLoyalty() {
        for (SubscriptionStatus status : new SubscriptionStatus[] {
                SubscriptionStatus.PAST_DUE, SubscriptionStatus.UNPAID, SubscriptionStatus.INCOMPLETE,
                SubscriptionStatus.INCOMPLETE_EXPIRED, SubscriptionStatus.PAUSED}) {
            assertThat(access.evaluate(subscription(status, false), now).loyaltyOperationsAllowed())
                    .as(status.name())
                    .isFalse();
        }
    }

    @Test
    void manualOverrideIsSeparateFromStripeStatus() {
        SubscriptionEntity subscription = subscription(SubscriptionStatus.PAST_DUE, true);
        subscription.setManualOverridePlanId(UUID.randomUUID());
        subscription.setManualOverrideUntil(now.plusSeconds(3600));
        SubscriptionAccessService.Decision decision = access.evaluate(subscription, now);
        assertThat(decision.loyaltyOperationsAllowed()).isTrue();
        assertThat(decision.accessSource()).isEqualTo("MANUAL_OVERRIDE");
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.PAST_DUE);
    }

    private SubscriptionEntity subscription(SubscriptionStatus status, boolean outstanding) {
        SubscriptionEntity subscription = new SubscriptionEntity();
        subscription.setStatus(status);
        subscription.setRenewalPaymentOutstanding(outstanding);
        return subscription;
    }
}
