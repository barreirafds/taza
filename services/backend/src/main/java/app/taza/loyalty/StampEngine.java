package app.taza.loyalty;

import app.taza.billing.EntitlementService;
import app.taza.billing.SubscriptionAccessService;
import app.taza.common.ApiException;
import app.taza.common.Json;
import app.taza.domain.BusinessEntity;
import app.taza.domain.BusinessLocationEntity;
import app.taza.domain.CampaignEntity;
import app.taza.domain.CampaignRuleEntity;
import app.taza.domain.CustomerEntity;
import app.taza.domain.Enums.CampaignStatus;
import app.taza.domain.Enums.CampaignType;
import app.taza.domain.Enums.CardStatus;
import app.taza.domain.Enums.LocationStatus;
import app.taza.domain.Enums.MembershipRole;
import app.taza.domain.Enums.OutboxStatus;
import app.taza.domain.Enums.ProgramStatus;
import app.taza.domain.Enums.ResetBehavior;
import app.taza.domain.Enums.RewardStatus;
import app.taza.domain.Enums.TransactionType;
import app.taza.domain.LoyaltyCardEntity;
import app.taza.domain.LoyaltyProgramEntity;
import app.taza.domain.LoyaltyTransactionEntity;
import app.taza.domain.OutboxEventEntity;
import app.taza.domain.PurchaseEntity;
import app.taza.domain.RewardEntity;
import app.taza.domain.RewardRedemptionEntity;
import app.taza.repo.BusinessRepository;
import app.taza.repo.CampaignRepository;
import app.taza.repo.CampaignRuleRepository;
import app.taza.repo.CustomerRepository;
import app.taza.repo.EmployeePermissionRepository;
import app.taza.repo.LocationRepository;
import app.taza.repo.MembershipRepository;
import app.taza.repo.LoyaltyCardRepository;
import app.taza.repo.LoyaltyProgramRepository;
import app.taza.repo.LoyaltyTransactionRepository;
import app.taza.repo.OutboxEventRepository;
import app.taza.repo.PurchaseRepository;
import app.taza.repo.RewardRedemptionRepository;
import app.taza.repo.RewardRepository;
import app.taza.tenant.TenantContext;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Service
public class StampEngine {

    private final SubscriptionAccessService access;
    private final EntitlementService entitlements;
    private final BusinessRepository businesses;
    private final CustomerRepository customers;
    private final LoyaltyProgramRepository programs;
    private final LoyaltyCardRepository cards;
    private final PurchaseRepository purchases;
    private final LoyaltyTransactionRepository transactions;
    private final RewardRepository rewards;
    private final RewardRedemptionRepository redemptions;
    private final LocationRepository locations;
    private final CampaignRepository campaigns;
    private final CampaignRuleRepository rules;
    private final EmployeePermissionRepository permissions;
    private final MembershipRepository memberships;
    private final OutboxEventRepository outbox;
    private final Clock clock;

    public StampEngine(
            SubscriptionAccessService access,
            EntitlementService entitlements,
            BusinessRepository businesses,
            CustomerRepository customers,
            LoyaltyProgramRepository programs,
            LoyaltyCardRepository cards,
            PurchaseRepository purchases,
            LoyaltyTransactionRepository transactions,
            RewardRepository rewards,
            RewardRedemptionRepository redemptions,
            LocationRepository locations,
            CampaignRepository campaigns,
            CampaignRuleRepository rules,
            EmployeePermissionRepository permissions,
            MembershipRepository memberships,
            OutboxEventRepository outbox,
            Clock clock) {
        this.access = access;
        this.entitlements = entitlements;
        this.businesses = businesses;
        this.customers = customers;
        this.programs = programs;
        this.cards = cards;
        this.purchases = purchases;
        this.transactions = transactions;
        this.rewards = rewards;
        this.redemptions = redemptions;
        this.locations = locations;
        this.campaigns = campaigns;
        this.rules = rules;
        this.permissions = permissions;
        this.memberships = memberships;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ResolvedCard resolve(String rawCode) {
        TenantContext.Tenant tenant = TenantContext.require();
        access.requireLoyalty(tenant.businessId());
        CustomerEntity customer = customerInTenant(tenant.businessId(), rawCode);
        LoyaltyCardEntity card = primaryCard(tenant.businessId(), customer.getId());
        LoyaltyProgramEntity program = programs.findByIdAndBusinessId(card.getProgramId(), tenant.businessId()).orElseThrow();
        return view(customer, program, card);
    }

    @Transactional
    public PurchaseOutcome registerPurchase(String rawCode, long amountMinor, String idempotencyKey, UUID locationId, UUID programId) {
        TenantContext.Tenant tenant = TenantContext.require();
        access.requireLoyalty(tenant.businessId());
        entitlements.requireFeature(tenant.businessId(), "loyalty.stamps");
        requireStaffPermission(tenant, "loyalty.purchase");
        PurchaseEntity existing = purchases.findByBusinessIdAndIdempotencyKey(tenant.businessId(), idempotencyKey).orElse(null);
        if (existing != null) {
            return outcome(existing);
        }
        CustomerEntity customer = customerInTenant(tenant.businessId(), rawCode);
        LoyaltyProgramEntity program = selectProgram(tenant.businessId(), customer.getId(), programId);
        assertOperational(program);
        BusinessLocationEntity location = selectLocation(tenant.businessId(), locationId, program);
        BusinessEntity business = businesses.findById(tenant.businessId()).orElseThrow();

        PurchaseEntity purchase = new PurchaseEntity();
        purchase.setBusinessId(tenant.businessId());
        purchase.setLocationId(location == null ? null : location.getId());
        purchase.setCustomerId(customer.getId());
        purchase.setProgramId(program.getId());
        purchase.setEmployeeUserId(tenant.userId());
        purchase.setAmountMinor(amountMinor);
        purchase.setCurrency(program.getCurrency());
        purchase.setIdempotencyKey(idempotencyKey);
        purchase.setPurchasedAt(clock.instant());

        if (program.getProgramExpiresAt() != null && clock.instant().isAfter(program.getProgramExpiresAt())) {
            return reject(purchase, "PROGRAM_EXPIRED");
        }
        if (amountMinor < program.getMinPurchaseAmountMinor()) {
            return reject(purchase, "BELOW_MINIMUM");
        }
        LoyaltyCardEntity card = cards.findByCustomerIdAndProgramId(customer.getId(), program.getId())
                .orElseThrow(() -> ApiException.notFound("This customer is not enrolled in the program."));
        card = cards.findForUpdate(card.getId(), tenant.businessId()).orElseThrow();
        ZoneId zone = ZoneId.of(business.getTimezone());
        ZonedDateTime zoned = clock.instant().atZone(zone);
        Instant start = zoned.toLocalDate().atStartOfDay(zone).toInstant();
        Instant end = zoned.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant();
        int already = transactions.sumStamps(card.getId(), TransactionType.STAMP_EARNED, start, end).intValue();
        int cap = program.getMaxStampsPerDay() == null ? Integer.MAX_VALUE : program.getMaxStampsPerDay();
        if (already >= cap) {
            return reject(purchase, "DAILY_CAP");
        }
        int multiplier = multiplier(business, program, clock.instant());
        int credit = Math.min(multiplier, cap - already);
        purchase.setEligible(true);
        try {
            purchases.saveAndFlush(purchase);
        } catch (DataIntegrityViolationException exception) {
            return outcome(purchases.findByBusinessIdAndIdempotencyKey(tenant.businessId(), idempotencyKey).orElseThrow());
        }
        List<UUID> earned = applyStamps(card, program, credit, TransactionType.STAMP_EARNED, purchase.getId(), tenant.userId(), "stamp:" + idempotencyKey, "Qualifying purchase");
        queueWallet(card);
        return new PurchaseOutcome(true, null, purchase.getId(), credit, card.getStampBalance(), earned, customer.getPublicCode(), program.getStampsRequired());
    }

    @Transactional
    public RedeemOutcome redeem(UUID rewardId, String idempotencyKey, UUID locationId) {
        TenantContext.Tenant tenant = TenantContext.require();
        access.requireLoyalty(tenant.businessId());
        requireStaffPermission(tenant, "loyalty.redeem");
        RewardRedemptionEntity existing = redemptions.findByBusinessIdAndIdempotencyKey(tenant.businessId(), idempotencyKey).orElse(null);
        if (existing != null) {
            RewardEntity reward = rewards.findById(existing.getRewardId()).orElseThrow();
            return new RedeemOutcome(reward.getId(), reward.getRewardName(), true);
        }
        RewardEntity reward = rewards.findForUpdate(rewardId, tenant.businessId()).orElseThrow(() -> ApiException.notFound("Reward was not found."));
        if (reward.getExpiresAt() != null && clock.instant().isAfter(reward.getExpiresAt()) && reward.getStatus() == RewardStatus.AVAILABLE) {
            reward.setStatus(RewardStatus.EXPIRED);
            throw ApiException.conflict("REWARD_EXPIRED", "This reward has expired.");
        }
        if (reward.getStatus() != RewardStatus.AVAILABLE) {
            throw ApiException.conflict("REWARD_UNAVAILABLE", "This reward cannot be redeemed.");
        }
        reward.setStatus(RewardStatus.REDEEMED);
        RewardRedemptionEntity redemption = new RewardRedemptionEntity();
        redemption.setBusinessId(tenant.businessId());
        redemption.setRewardId(reward.getId());
        redemption.setLocationId(locationId);
        redemption.setRedeemedByUserId(tenant.userId());
        redemption.setIdempotencyKey(idempotencyKey);
        try {
            redemptions.saveAndFlush(redemption);
        } catch (DataIntegrityViolationException exception) {
            throw ApiException.conflict("REWARD_UNAVAILABLE", "This reward was already redeemed.");
        }
        LoyaltyCardEntity card = cards.findByIdAndBusinessId(reward.getCardId(), tenant.businessId()).orElseThrow();
        LoyaltyTransactionEntity ledger = new LoyaltyTransactionEntity();
        ledger.setBusinessId(tenant.businessId());
        ledger.setCardId(card.getId());
        ledger.setTransactionType(TransactionType.REWARD_REDEEMED);
        ledger.setStampsDelta(0);
        ledger.setStampBalanceAfter(card.getStampBalance());
        ledger.setIdempotencyKey("redeem:" + idempotencyKey);
        ledger.setActorUserId(tenant.userId());
        ledger.setNote(reward.getRewardName());
        transactions.save(ledger);
        queueWallet(card);
        return new RedeemOutcome(reward.getId(), reward.getRewardName(), false);
    }

    @Transactional
    public void grantWelcome(LoyaltyCardEntity card, LoyaltyProgramEntity program) {
        if (program.getWelcomeStamps() <= 0) {
            return;
        }
        if (!entitlements.decide(program.getBusinessId(), "marketing.welcome_reward").allowed()) {
            return;
        }
        LoyaltyCardEntity locked = cards.findForUpdate(card.getId(), program.getBusinessId()).orElseThrow();
        applyStamps(locked, program, program.getWelcomeStamps(), TransactionType.WELCOME_STAMP, null, null, "welcome:" + locked.getId(), "Welcome stamps");
        queueWallet(locked);
    }

    private List<UUID> applyStamps(LoyaltyCardEntity card, LoyaltyProgramEntity program, int credit, TransactionType type, UUID purchaseId, UUID actor, String idempotencyKey, String note) {
        int balance = card.getStampBalance() + credit;
        card.setLifetimeStamps(card.getLifetimeStamps() + credit);
        writeLedger(card, type, credit, balance, purchaseId, actor, idempotencyKey, note);
        List<UUID> earned = new ArrayList<>();
        while (balance >= program.getStampsRequired()) {
            int consumed = program.getResetBehavior() == ResetBehavior.RESET ? balance : program.getStampsRequired();
            balance = program.getResetBehavior() == ResetBehavior.RESET ? 0 : balance - program.getStampsRequired();
            RewardEntity reward = new RewardEntity();
            reward.setBusinessId(card.getBusinessId());
            reward.setCardId(card.getId());
            reward.setProgramId(program.getId());
            reward.setCustomerId(card.getCustomerId());
            reward.setStatus(RewardStatus.AVAILABLE);
            reward.setRewardName(program.getRewardName());
            reward.setEarnedAt(clock.instant());
            if (program.getRewardExpiresDays() != null) {
                reward.setExpiresAt(clock.instant().plus(java.time.Duration.ofDays(program.getRewardExpiresDays())));
            }
            rewards.save(reward);
            LoyaltyTransactionEntity rewardTx = writeLedger(card, TransactionType.REWARD_EARNED, -consumed, balance, purchaseId, actor, idempotencyKey + ":reward:" + reward.getId(), program.getRewardName());
            reward.setEarningTransactionId(rewardTx.getId());
            earned.add(reward.getId());
            if (program.getResetBehavior() == ResetBehavior.RESET) {
                break;
            }
        }
        card.setStampBalance(balance);
        return earned;
    }

    private LoyaltyTransactionEntity writeLedger(LoyaltyCardEntity card, TransactionType type, int delta, int balanceAfter, UUID purchaseId, UUID actor, String key, String note) {
        LoyaltyTransactionEntity row = new LoyaltyTransactionEntity();
        row.setBusinessId(card.getBusinessId());
        row.setCardId(card.getId());
        row.setPurchaseId(purchaseId);
        row.setTransactionType(type);
        row.setStampsDelta(delta);
        row.setStampBalanceAfter(balanceAfter);
        row.setIdempotencyKey(key);
        row.setActorUserId(actor);
        row.setNote(note);
        return transactions.save(row);
    }

    private int multiplier(BusinessEntity business, LoyaltyProgramEntity program, Instant now) {
        int multiplier = 1;
        CampaignEntity winner = null;
        for (CampaignEntity campaign : campaigns.findByBusinessIdAndStatus(business.getId(), CampaignStatus.ACTIVE)) {
            if (campaign.getProgramId() != null && !campaign.getProgramId().equals(program.getId())) {
                continue;
            }
            if (campaign.getStartsAt() != null && now.isBefore(campaign.getStartsAt())) {
                continue;
            }
            if (campaign.getEndsAt() != null && now.isAfter(campaign.getEndsAt())) {
                continue;
            }
            if (campaign.getUsageLimit() != null && campaign.getTimesApplied() >= campaign.getUsageLimit()) {
                continue;
            }
            int candidate = switch (campaign.getCampaignType()) {
                case DOUBLE_STAMPS -> entitlements.decide(business.getId(), "marketing.double_stamps").allowed()
                        ? ruleInt(campaign.getId(), "multiplier", 2) : 1;
                case HAPPY_HOUR -> entitlements.decide(business.getId(), "marketing.happy_hour").allowed() && happyHour(campaign, now, ZoneId.of(business.getTimezone()))
                        ? ruleInt(campaign.getId(), "multiplier", 2) : 1;
                default -> 1;
            };
            if (candidate > multiplier) {
                multiplier = candidate;
                winner = campaign;
            }
        }
        if (winner != null) {
            winner.setTimesApplied(winner.getTimesApplied() + 1);
        }
        return multiplier;
    }

    private boolean happyHour(CampaignEntity campaign, Instant now, ZoneId zone) {
        JsonNode window = Json.read(ruleValue(campaign.getId(), "window"));
        if (window == null || window.isNull()) {
            return false;
        }
        ZonedDateTime zoned = now.atZone(zone);
        int day = zoned.getDayOfWeek().getValue();
        boolean dayMatches = false;
        for (JsonNode value : window.path("days")) {
            if (value.asInt() == day) {
                dayMatches = true;
            }
        }
        if (!dayMatches && window.path("days").isArray() && !window.path("days").isEmpty()) {
            return false;
        }
        LocalTime start = LocalTime.parse(window.path("start").asString("00:00"));
        LocalTime end = LocalTime.parse(window.path("end").asString("23:59"));
        LocalTime time = zoned.toLocalTime();
        if (end.isAfter(start)) {
            return !time.isBefore(start) && time.isBefore(end);
        }
        return !time.isBefore(start) || time.isBefore(end);
    }

    private int ruleInt(UUID campaignId, String key, int fallback) {
        String raw = ruleValue(campaignId, key);
        if (raw == null) {
            raw = ruleValue(campaignId, "window");
        }
        if (raw == null) {
            return fallback;
        }
        JsonNode node = Json.read(raw);
        if (node.isNumber()) {
            return node.asInt(fallback);
        }
        return Json.intAt(node, key, fallback);
    }

    private String ruleValue(UUID campaignId, String key) {
        return rules.findByCampaignId(campaignId).stream()
                .filter(rule -> rule.getRuleKey().equals(key))
                .map(CampaignRuleEntity::getRuleValue)
                .findFirst()
                .orElse(null);
    }

    private void assertOperational(LoyaltyProgramEntity program) {
        if (program.getStatus() != ProgramStatus.ACTIVE || !withinProgramAllowance(program)) {
            throw ApiException.forbidden("LIMIT_RESOLUTION_REQUIRED", "This program is paused or over the plan allowance. The owner can pause extra programs without deleting them.");
        }
    }

    private boolean withinProgramAllowance(LoyaltyProgramEntity program) {
        int limit = entitlements.limit(program.getBusinessId(), "programs.active");
        return programs.findByBusinessIdAndStatusOrderByCreatedAtAsc(program.getBusinessId(), ProgramStatus.ACTIVE).stream()
                .limit(Math.max(limit, 0))
                .anyMatch(item -> item.getId().equals(program.getId()));
    }

    private BusinessLocationEntity selectLocation(UUID businessId, UUID requested, LoyaltyProgramEntity program) {
        List<BusinessLocationEntity> active = locations.findByBusinessIdOrderByCreatedAtAsc(businessId).stream()
                .filter(location -> location.getStatus() == LocationStatus.ACTIVE)
                .toList();
        int limit = entitlements.limit(businessId, "locations.active");
        List<UUID> allowed = active.stream().limit(Math.max(limit, 0)).map(BusinessLocationEntity::getId).toList();
        BusinessLocationEntity location;
        if (requested != null) {
            location = locations.findByIdAndBusinessId(requested, businessId).orElseThrow(() -> ApiException.notFound("Location was not found."));
        } else if (program.getLocationId() != null) {
            location = locations.findByIdAndBusinessId(program.getLocationId(), businessId).orElse(null);
        } else if (active.size() == 1) {
            location = active.getFirst();
        } else {
            throw ApiException.badRequest("LOCATION_REQUIRED", "Choose the location for this purchase.");
        }
        if (location != null && !allowed.contains(location.getId())) {
            throw ApiException.forbidden("LIMIT_RESOLUTION_REQUIRED", "This location is over the plan allowance. Disable extra locations without deleting their history.");
        }
        if (program.getLocationId() == null && active.size() > 1 && !entitlements.decide(businessId, "locations.cross_program").allowed()) {
            throw ApiException.forbidden("FEATURE_UNAVAILABLE", "Cross-location programs require a higher plan.");
        }
        if (program.getLocationId() != null && location != null && !program.getLocationId().equals(location.getId())) {
            throw ApiException.badRequest("LOCATION_MISMATCH", "This program does not apply at the selected location.");
        }
        return location;
    }

    private LoyaltyProgramEntity selectProgram(UUID businessId, UUID customerId, UUID programId) {
        if (programId != null) {
            return programs.findByIdAndBusinessId(programId, businessId).orElseThrow(() -> ApiException.notFound("Program was not found."));
        }
        List<LoyaltyCardEntity> owned = cards.findByBusinessIdAndCustomerId(businessId, customerId);
        if (owned.isEmpty()) {
            throw ApiException.notFound("This customer is not enrolled.");
        }
        return programs.findByIdAndBusinessId(owned.getFirst().getProgramId(), businessId).orElseThrow();
    }

    private LoyaltyCardEntity primaryCard(UUID businessId, UUID customerId) {
        return cards.findByBusinessIdAndCustomerId(businessId, customerId).stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("This customer is not enrolled."));
    }

    private CustomerEntity customerInTenant(UUID businessId, String rawCode) {
        String code = extractCode(rawCode);
        CustomerEntity customer = customers.findByPublicCode(code).filter(found -> found.getBusinessId().equals(businessId))
                .orElseThrow(() -> ApiException.notFound("No loyalty card matches this code."));
        if (customer.isAnonymized()) {
            throw ApiException.notFound("No loyalty card matches this code.");
        }
        return customer;
    }

    static String extractCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.badRequest("CODE_REQUIRED", "Enter or scan a customer code.");
        }
        String value = raw.trim();
        int slash = value.lastIndexOf('/');
        if (value.startsWith("http") && slash >= 0) {
            value = value.substring(slash + 1);
        }
        int query = value.indexOf('?');
        if (query >= 0) {
            value = value.substring(0, query);
        }
        return value;
    }

    private void requireStaffPermission(TenantContext.Tenant tenant, String key) {
        if (tenant.role() == MembershipRole.BUSINESS_OWNER || tenant.role() == MembershipRole.BUSINESS_MANAGER) {
            return;
        }
        if (!entitlements.decide(tenant.businessId(), "staff.custom_permissions").allowed()) {
            return;
        }
        memberships.findByBusinessIdAndUserId(tenant.businessId(), tenant.userId()).ifPresent(membership ->
                permissions.findByMembershipIdAndPermissionKey(membership.getId(), key).ifPresent(permission -> {
                    if (!permission.isAllowed()) {
                        throw ApiException.forbidden("PERMISSION_DENIED", "Your account cannot perform this loyalty action.");
                    }
                }));
    }

    private PurchaseOutcome reject(PurchaseEntity purchase, String reason) {
        purchase.setEligible(false);
        purchase.setRejectionReason(reason);
        try {
            purchases.saveAndFlush(purchase);
        } catch (DataIntegrityViolationException exception) {
            return outcome(purchases.findByBusinessIdAndIdempotencyKey(purchase.getBusinessId(), purchase.getIdempotencyKey()).orElseThrow());
        }
        return new PurchaseOutcome(false, reason, purchase.getId(), 0, null, List.of(), null, null);
    }

    private PurchaseOutcome outcome(PurchaseEntity purchase) {
        if (!purchase.isEligible()) {
            return new PurchaseOutcome(false, purchase.getRejectionReason(), purchase.getId(), 0, null, List.of(), null, null);
        }
        int stamps = transactions.findByPurchaseId(purchase.getId()).stream()
                .filter(row -> row.getTransactionType() == TransactionType.STAMP_EARNED)
                .mapToInt(LoyaltyTransactionEntity::getStampsDelta)
                .sum();
        LoyaltyCardEntity card = cards.findByCustomerIdAndProgramId(purchase.getCustomerId(), purchase.getProgramId()).orElseThrow();
        LoyaltyProgramEntity program = programs.findById(purchase.getProgramId()).orElseThrow();
        return new PurchaseOutcome(true, null, purchase.getId(), stamps, card.getStampBalance(), List.of(), null, program.getStampsRequired());
    }

    private ResolvedCard view(CustomerEntity customer, LoyaltyProgramEntity program, LoyaltyCardEntity card) {
        List<RewardEntity> available = rewards.findByCardIdAndStatusOrderByEarnedAtAsc(card.getId(), RewardStatus.AVAILABLE);
        return new ResolvedCard(customer.getId(), customer.getFirstName(), customer.getPublicCode(), program.getId(), program.getName(), program.getRewardName(), program.getStampsRequired(), card.getStampBalance(), card.getLifetimeStamps(), available.stream().map(reward -> new RewardView(reward.getId(), reward.getRewardName(), reward.getStatus().name(), reward.getExpiresAt())).toList());
    }

    private void queueWallet(LoyaltyCardEntity card) {
        OutboxEventEntity event = new OutboxEventEntity();
        event.setBusinessId(card.getBusinessId());
        event.setAggregateType("loyalty_card");
        event.setAggregateId(card.getId());
        event.setEventType("WALLET_SYNC");
        event.setPayload(Json.write(java.util.Map.of("cardId", card.getId().toString())));
        event.setStatus(OutboxStatus.PENDING);
        event.setAttempts(0);
        event.setNextAttemptAt(clock.instant());
        outbox.save(event);
    }

    public record ResolvedCard(UUID customerId, String firstName, String publicCode, UUID programId, String programName, String rewardName, int stampsRequired, int stampBalance, int lifetimeStamps, List<RewardView> rewards) {}
    public record RewardView(UUID id, String name, String status, Instant expiresAt) {}
    public record PurchaseOutcome(boolean eligible, String rejectionReason, UUID purchaseId, int stampsIssued, Integer stampBalance, List<UUID> rewardsEarned, String publicCode, Integer stampsRequired) {}
    public record RedeemOutcome(UUID rewardId, String rewardName, boolean replayed) {}
}
