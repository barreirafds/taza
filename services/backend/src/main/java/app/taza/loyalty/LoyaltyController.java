package app.taza.loyalty;

import app.taza.domain.Enums.RewardStatus;
import app.taza.domain.LoyaltyTransactionEntity;
import app.taza.domain.RewardEntity;
import app.taza.repo.LoyaltyTransactionRepository;
import app.taza.repo.RewardRepository;
import app.taza.tenant.TenantContext;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LoyaltyController {

    private final StampEngine engine;
    private final LoyaltyTransactionRepository transactions;
    private final RewardRepository rewards;

    public LoyaltyController(StampEngine engine, LoyaltyTransactionRepository transactions, RewardRepository rewards) {
        this.engine = engine;
        this.transactions = transactions;
        this.rewards = rewards;
    }

    @PostMapping("/api/v1/loyalty/resolve")
    public StampEngine.ResolvedCard resolve(@RequestBody CodeRequest request) {
        return engine.resolve(request.code());
    }

    @PostMapping("/api/v1/loyalty/purchases")
    public StampEngine.PurchaseOutcome purchase(@RequestBody PurchaseRequest request) {
        return engine.registerPurchase(request.code(), request.amountMinor(), request.idempotencyKey(), request.locationId(), request.programId());
    }

    @PostMapping("/api/v1/loyalty/redemptions")
    public StampEngine.RedeemOutcome redeem(@RequestBody RedeemRequest request) {
        return engine.redeem(UUID.fromString(request.rewardId()), request.idempotencyKey(), request.locationId());
    }

    @GetMapping("/api/v1/loyalty/transactions")
    public List<TransactionView> transactions(@RequestParam(required = false) UUID cardId) {
        UUID businessId = TenantContext.require().businessId();
        List<LoyaltyTransactionEntity> rows = cardId == null
                ? transactions.findTop100ByBusinessIdOrderByCreatedAtDesc(businessId)
                : transactions.findByCardIdAndBusinessIdOrderByCreatedAtDesc(cardId, businessId);
        return rows.stream().map(TransactionView::from).toList();
    }

    @GetMapping("/api/v1/rewards")
    public List<RewardView> rewards(@RequestParam(required = false) UUID customerId) {
        UUID businessId = TenantContext.require().businessId();
        List<RewardEntity> rows = customerId == null
                ? rewards.findTop100ByBusinessIdOrderByEarnedAtDesc(businessId)
                : rewards.findByBusinessIdAndCustomerIdOrderByEarnedAtDesc(businessId, customerId);
        return rows.stream().map(RewardView::from).toList();
    }

    public record CodeRequest(@NotBlank String code) {}
    public record PurchaseRequest(@NotBlank String code, @PositiveOrZero long amountMinor, @NotBlank String idempotencyKey, UUID locationId, UUID programId) {}
    public record RedeemRequest(@NotBlank String rewardId, @NotBlank String idempotencyKey, UUID locationId) {}
    public record TransactionView(UUID id, UUID cardId, String type, int stampsDelta, int stampBalanceAfter, Instant createdAt, String note) {
        static TransactionView from(LoyaltyTransactionEntity row) {
            return new TransactionView(row.getId(), row.getCardId(), row.getTransactionType().name(), row.getStampsDelta(), row.getStampBalanceAfter(), row.getCreatedAt(), row.getNote());
        }
    }
    public record RewardView(UUID id, UUID customerId, String name, String status, Instant earnedAt, Instant expiresAt) {
        static RewardView from(RewardEntity reward) {
            return new RewardView(reward.getId(), reward.getCustomerId(), reward.getRewardName(), reward.getStatus().name(), reward.getEarnedAt(), reward.getExpiresAt());
        }
    }
}
