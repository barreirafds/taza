package app.taza.admin;

import app.taza.audit.AuditService;
import app.taza.common.ApiException;
import app.taza.domain.BusinessEntity;
import app.taza.domain.Enums.SubscriptionStatus;
import app.taza.domain.SubscriptionEntity;
import app.taza.domain.SubscriptionPlanEntity;
import app.taza.domain.SupportCaseEntity;
import app.taza.repo.AuditLogRepository;
import app.taza.repo.BillingEventRepository;
import app.taza.repo.BusinessRepository;
import app.taza.repo.SubscriptionPlanRepository;
import app.taza.repo.SubscriptionRepository;
import app.taza.repo.SupportCaseRepository;
import app.taza.repo.WalletSyncLogRepository;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import app.taza.security.AuthPrincipal;

@RestController
public class AdminController {

    private final BusinessRepository businesses;
    private final SubscriptionRepository subscriptions;
    private final SubscriptionPlanRepository plans;
    private final BillingEventRepository billingEvents;
    private final AuditLogRepository auditLogs;
    private final SupportCaseRepository supportCases;
    private final WalletSyncLogRepository walletLogs;
    private final AuditService audit;

    public AdminController(
            BusinessRepository businesses,
            SubscriptionRepository subscriptions,
            SubscriptionPlanRepository plans,
            BillingEventRepository billingEvents,
            AuditLogRepository auditLogs,
            SupportCaseRepository supportCases,
            WalletSyncLogRepository walletLogs,
            AuditService audit) {
        this.businesses = businesses;
        this.subscriptions = subscriptions;
        this.plans = plans;
        this.billingEvents = billingEvents;
        this.auditLogs = auditLogs;
        this.supportCases = supportCases;
        this.walletLogs = walletLogs;
        this.audit = audit;
    }

    @GetMapping("/api/v1/admin/overview")
    public Map<String, Object> overview() {
        List<SubscriptionEntity> all = subscriptions.findAll();
        long active = all.stream().filter(item -> item.getStatus() == SubscriptionStatus.ACTIVE).count();
        long trialing = all.stream().filter(item -> item.getStatus() == SubscriptionStatus.TRIALING).count();
        long pastDue = all.stream().filter(item -> item.getStatus() == SubscriptionStatus.PAST_DUE || item.isRenewalPaymentOutstanding()).count();
        long mrr = all.stream().filter(item -> item.getStatus() == SubscriptionStatus.ACTIVE).mapToLong(this::monthlyValue).sum();
        long trialsStarted = all.stream().filter(item -> item.getTrialStartedAt() != null).count();
        long converted = all.stream().filter(item -> item.getTrialStartedAt() != null && item.getActivatedAt() != null).count();
        Instant monthAgo = Instant.now().minus(30, ChronoUnit.DAYS);
        long canceledRecently = all.stream().filter(item -> item.getCanceledAt() != null && item.getCanceledAt().isAfter(monthAgo)).count();
        return Map.of(
                "merchants", businesses.count(),
                "activeMerchants", active,
                "trialing", trialing,
                "pastDueOrFailed", pastDue,
                "mrrMinor", mrr,
                "arrMinor", mrr * 12,
                "currency", "EUR",
                "trialConversionRate", trialsStarted == 0 ? 0 : (double) converted / trialsStarted,
                "canceledLast30Days", canceledRecently,
                "source", "Calculated from local subscription records. Manual overrides are excluded from MRR.");
    }

    @GetMapping("/api/v1/admin/businesses")
    public List<BusinessEntity> businesses() { return businesses.findAll(); }

    @GetMapping("/api/v1/admin/businesses/{id}")
    public Map<String, Object> business(@PathVariable UUID id) {
        BusinessEntity business = businesses.findById(id).orElseThrow(() -> ApiException.notFound("Business was not found."));
        SubscriptionEntity subscription = subscriptions.findByBusinessId(id).orElse(null);
        return Map.of("business", business, "subscription", subscription == null ? Map.of() : subscription);
    }

    @GetMapping("/api/v1/admin/subscriptions")
    public List<SubscriptionEntity> subscriptions() { return subscriptions.findAll(); }

    @GetMapping("/api/v1/admin/plans")
    public List<SubscriptionPlanEntity> plans() { return plans.findAll(); }

    @GetMapping("/api/v1/admin/billing-events")
    public List<app.taza.domain.BillingEventEntity> events() { return billingEvents.findAll(); }

    @GetMapping("/api/v1/admin/audit-logs")
    public List<app.taza.domain.AuditLogEntity> audits() { return auditLogs.findTop200ByOrderByCreatedAtDesc(); }

    @GetMapping("/api/v1/admin/support-cases")
    public List<SupportCaseEntity> cases() { return supportCases.findTop200ByOrderByCreatedAtDesc(); }

    @GetMapping("/api/v1/admin/wallet-logs")
    public Map<String, String> walletNote() {
        return Map.of("note", "Wallet logs are stored per business. Open a merchant to inspect synchronization.");
    }

    @PostMapping("/api/v1/admin/businesses/{id}/override")
    public SubscriptionEntity override(@AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id, @RequestBody OverrideRequest request) {
        SubscriptionEntity subscription = subscriptions.findByBusinessId(id).orElseThrow(() -> ApiException.notFound("Subscription was not found."));
        SubscriptionPlanEntity plan = plans.findByCode(request.planCode()).orElseThrow(() -> ApiException.badRequest("PLAN_NOT_FOUND", "Plan was not found."));
        Instant until = Instant.parse(request.until());
        if (!until.isAfter(Instant.now()) || until.isAfter(Instant.now().plus(30, ChronoUnit.DAYS))) {
            throw ApiException.badRequest("OVERRIDE_WINDOW", "Overrides must end within 30 days.");
        }
        subscription.setManualOverridePlanId(plan.getId());
        subscription.setManualOverrideUntil(until);
        subscription.setManualOverrideReason(request.reason());
        subscription.setManualOverrideActor(principal.userId());
        audit.record(id, principal.userId(), "MANUAL_OVERRIDE_GRANTED", "subscription", subscription.getId().toString(), Map.of("until", until.toString(), "plan", plan.getCode(), "reason", request.reason()));
        return subscription;
    }

    @DeleteMapping("/api/v1/admin/businesses/{id}/override")
    public SubscriptionEntity clearOverride(@AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        SubscriptionEntity subscription = subscriptions.findByBusinessId(id).orElseThrow();
        subscription.setManualOverridePlanId(null);
        subscription.setManualOverrideUntil(null);
        subscription.setManualOverrideReason(null);
        subscription.setManualOverrideActor(null);
        audit.record(id, principal.userId(), "MANUAL_OVERRIDE_CLEARED", "subscription", subscription.getId().toString(), Map.of());
        return subscription;
    }

    private long monthlyValue(SubscriptionEntity subscription) {
        SubscriptionPlanEntity plan = plans.findById(subscription.getPlanId()).orElse(null);
        if (plan == null || subscription.getManualOverridePlanId() != null) {
            return 0;
        }
        if (subscription.getBillingInterval() != null && subscription.getBillingInterval().name().equals("YEARLY")) {
            return plan.getYearlyPriceMinor() / 12;
        }
        return plan.getMonthlyPriceMinor();
    }

    public record OverrideRequest(@NotBlank String planCode, @NotBlank String until, @NotBlank String reason) {}
}
