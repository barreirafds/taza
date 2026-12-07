package app.taza.platform;

import app.taza.billing.BillingService;
import app.taza.billing.BillingSyncService;
import app.taza.billing.StripeBillingGateway;
import app.taza.domain.Enums.OutboxStatus;
import app.taza.domain.Enums.SubscriptionStatus;
import app.taza.domain.OutboxEventEntity;
import app.taza.domain.SubscriptionEntity;
import app.taza.repo.OutboxEventRepository;
import app.taza.repo.SubscriptionRepository;
import app.taza.wallet.WalletService;
import java.util.List;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import app.taza.common.Json;

@Component
public class PlatformJobs {

    private static final Logger log = LoggerFactory.getLogger(PlatformJobs.class);

    private final OutboxEventRepository outbox;
    private final WalletService wallets;
    private final SubscriptionRepository subscriptions;
    private final BillingService billing;
    private final BillingSyncService sync;
    private final StripeBillingGateway gateway;
    private final Clock clock;

    public PlatformJobs(OutboxEventRepository outbox, WalletService wallets, SubscriptionRepository subscriptions, BillingService billing, BillingSyncService sync, StripeBillingGateway gateway, Clock clock) {
        this.outbox = outbox;
        this.wallets = wallets;
        this.subscriptions = subscriptions;
        this.billing = billing;
        this.sync = sync;
        this.gateway = gateway;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 15000)
    @Transactional
    public void drainOutbox() {
        List<OutboxEventEntity> batch = outbox.findTop20ByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(OutboxStatus.PENDING, clock.instant());
        for (OutboxEventEntity event : batch) {
            try {
                if ("WALLET_SYNC".equals(event.getEventType())) {
                    JsonNode payload = Json.read(event.getPayload());
                    wallets.syncCard(java.util.UUID.fromString(payload.path("cardId").asString()));
                }
                event.setStatus(OutboxStatus.DONE);
            } catch (RuntimeException exception) {
                event.setAttempts(event.getAttempts() + 1);
                event.setLastError(exception.getMessage());
                event.setNextAttemptAt(clock.instant().plus(Duration.ofSeconds(Math.min(3600, 15L * event.getAttempts()))));
                if (event.getAttempts() >= 8) {
                    event.setStatus(OutboxStatus.FAILED);
                }
                log.info("Outbox event {} deferred: {}", event.getId(), exception.getMessage());
            }
        }
    }

    @Scheduled(fixedDelay = 600000)
    @Transactional
    public void expireTrials() {
        Instant now = clock.instant();
        for (SubscriptionEntity subscription : subscriptions.findByStatus(SubscriptionStatus.TRIALING)) {
            if (subscription.getStripeSubscriptionId() == null && subscription.getTrialEnd() != null && !subscription.getTrialEnd().isAfter(now)) {
                subscription.setStatus(SubscriptionStatus.INCOMPLETE_EXPIRED);
                subscription.setProviderStatus("incomplete_expired");
            }
        }
        billing.applyDueDowngrades();
    }

    @Scheduled(fixedDelay = 3600000)
    public void reconcileStripe() {
        if (gateway.mock()) {
            return;
        }
        for (SubscriptionEntity subscription : subscriptions.findAll()) {
            if (subscription.getStripeSubscriptionId() == null || subscription.getStripeSubscriptionId().startsWith("sub_mock_")) {
                continue;
            }
            try {
                sync.applySnapshot(subscription.getBusinessId(), gateway.retrieve(subscription.getStripeSubscriptionId()));
            } catch (RuntimeException exception) {
                log.warn("Stripe reconciliation skipped for {}: {}", subscription.getId(), exception.getMessage());
            }
        }
    }
}
