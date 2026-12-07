package app.taza.billing;

import app.taza.audit.AuditService;
import app.taza.billing.BillingSyncService.SubscriptionSnapshot;
import app.taza.common.ApiException;
import app.taza.config.TazaProperties;
import app.taza.domain.BillingCheckoutSessionEntity;
import app.taza.domain.BusinessEntity;
import app.taza.domain.Enums.BillingInterval;
import app.taza.domain.Enums.BillingProvider;
import app.taza.domain.Enums.CheckoutSessionStatus;
import app.taza.domain.Enums.LocationStatus;
import app.taza.domain.Enums.MembershipRole;
import app.taza.domain.Enums.MembershipStatus;
import app.taza.domain.Enums.ProgramStatus;
import app.taza.domain.InvoiceEntity;
import app.taza.domain.SubscriptionEntity;
import app.taza.domain.SubscriptionPlanEntity;
import app.taza.repo.BillingCheckoutSessionRepository;
import app.taza.repo.BusinessRepository;
import app.taza.repo.InvoiceRepository;
import app.taza.repo.LocationRepository;
import app.taza.repo.LoyaltyProgramRepository;
import app.taza.repo.MembershipRepository;
import app.taza.repo.SubscriptionPlanRepository;
import app.taza.repo.SubscriptionRepository;
import app.taza.repo.WalletSyncLogRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BillingService {

    private final TazaProperties properties;
    private final SubscriptionPlanRepository plans;
    private final SubscriptionRepository subscriptions;
    private final BusinessRepository businesses;
    private final BillingCheckoutSessionRepository checkoutSessions;
    private final InvoiceRepository invoices;
    private final MembershipRepository memberships;
    private final LocationRepository locations;
    private final LoyaltyProgramRepository programs;
    private final WalletSyncLogRepository walletLogs;
    private final StripeBillingGateway gateway;
    private final BillingSyncService sync;
    private final EntitlementService entitlements;
    private final SubscriptionAccessService access;
    private final AuditService audit;
    private final Clock clock;

    public BillingService(
            TazaProperties properties,
            SubscriptionPlanRepository plans,
            SubscriptionRepository subscriptions,
            BusinessRepository businesses,
            BillingCheckoutSessionRepository checkoutSessions,
            InvoiceRepository invoices,
            MembershipRepository memberships,
            LocationRepository locations,
            LoyaltyProgramRepository programs,
            WalletSyncLogRepository walletLogs,
            StripeBillingGateway gateway,
            BillingSyncService sync,
            EntitlementService entitlements,
            SubscriptionAccessService access,
            AuditService audit,
            Clock clock) {
        this.properties = properties;
        this.plans = plans;
        this.subscriptions = subscriptions;
        this.businesses = businesses;
        this.checkoutSessions = checkoutSessions;
        this.invoices = invoices;
        this.memberships = memberships;
        this.locations = locations;
        this.programs = programs;
        this.walletLogs = walletLogs;
        this.gateway = gateway;
        this.sync = sync;
        this.entitlements = entitlements;
        this.access = access;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PlanView> listPlans() {
        return plans.findByActiveTrueOrderBySortOrderAsc().stream().map(this::planView).toList();
    }

    @Transactional(readOnly = true)
    public SubscriptionView subscription(UUID businessId) {
        SubscriptionEntity subscription = subscriptions.findByBusinessId(businessId).orElseThrow(() -> ApiException.notFound("Subscription was not found."));
        SubscriptionPlanEntity plan = plans.findById(subscription.getPlanId()).orElseThrow();
        SubscriptionPlanEntity pending = subscription.getPendingPlanId() == null ? null : plans.findById(subscription.getPendingPlanId()).orElse(null);
        SubscriptionAccessService.Decision decision = access.evaluate(businessId);
        return new SubscriptionView(
                plan.getCode(),
                plan.getName(),
                subscription.getStatus().name(),
                subscription.getProviderStatus(),
                decision.accessSource(),
                decision.loyaltyOperationsAllowed(),
                decision.message(),
                subscription.getBillingInterval() == null ? null : subscription.getBillingInterval().name(),
                subscription.getTrialEnd(),
                subscription.getCurrentPeriodEnd(),
                subscription.isCancelAtPeriodEnd(),
                subscription.isRenewalPaymentOutstanding(),
                pending == null ? null : pending.getCode(),
                subscription.getPendingInterval() == null ? null : subscription.getPendingInterval().name(),
                gateway.mock() ? "mock" : "stripe");
    }

    @Transactional(readOnly = true)
    public EntitlementView entitlements(UUID businessId) {
        return new EntitlementView(entitlements.all(businessId), entitlements.limits(businessId), subscription(businessId));
    }

    @Transactional(readOnly = true)
    public UsageView usage(UUID businessId) {
        Instant monthStart = ZonedDateTime.now(clock).withZoneSameInstant(ZoneOffset.UTC).withDayOfMonth(1).toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC);
        BusinessEntity business = businesses.findById(businessId).orElseThrow();
        return new UsageView(
                count(programs.countByBusinessIdAndStatus(businessId, ProgramStatus.ACTIVE), entitlements.limit(businessId, "programs.active")),
                count(memberships.countByBusinessIdAndRoleNotAndStatus(businessId, MembershipRole.BUSINESS_OWNER, MembershipStatus.ACTIVE), entitlements.limit(businessId, "staff.employees")),
                count(locations.countByBusinessIdAndStatus(businessId, LocationStatus.ACTIVE), entitlements.limit(businessId, "locations.active")),
                count(walletLogs.countByBusinessIdAndCreatedAtGreaterThanEqual(businessId, monthStart), entitlements.limit(businessId, "wallet.updates_per_month")),
                business.isLimitsResolutionRequired());
    }

    @Transactional
    public CheckoutResponse checkout(UUID businessId, UUID actorId, String planCode, String interval, String promotionCode) {
        SubscriptionPlanEntity plan = plans.findByCode(planCode.toUpperCase()).filter(SubscriptionPlanEntity::isActive)
                .orElseThrow(() -> ApiException.badRequest("PLAN_NOT_FOUND", "Choose Essential, Pro, or Business."));
        BillingInterval billingInterval = BillingInterval.valueOf(interval.toUpperCase());
        String priceId = priceId(plan.getCode(), billingInterval.name());
        SubscriptionEntity subscription = subscriptions.findByBusinessId(businessId).orElseThrow();
        SubscriptionPlanEntity current = plans.findById(subscription.getPlanId()).orElseThrow();
        boolean paid = subscription.getStripeSubscriptionId() != null && subscription.getStatus() == app.taza.domain.Enums.SubscriptionStatus.ACTIVE;
        if (paid && plan.getSortOrder() < current.getSortOrder()) {
            return scheduleDowngrade(businessId, actorId, subscription, plan, billingInterval, priceId);
        }
        if (paid && gateway.mock()) {
            BillingCheckoutSessionEntity session = openSession(businessId, plan, billingInterval, BillingProvider.MOCK, null);
            return new CheckoutResponse(session.getId().toString(), mockCheckoutUrl(session.getId()), "mock", false, "Confirm the simulated payment to change plan. Access changes only after confirmation.");
        }
        if (paid) {
            SubscriptionSnapshot snapshot = gateway.updatePrice(subscription.getStripeSubscriptionId(), priceId);
            if ("active".equals(snapshot.status()) || "trialing".equals(snapshot.status())) {
                sync.applySnapshot(businessId, snapshot);
            }
            audit.record(businessId, actorId, "PLAN_CHANGE_REQUESTED", "subscription", subscription.getId().toString(), Map.of("plan", plan.getCode(), "interval", billingInterval.name()));
            return new CheckoutResponse(null, null, "stripe", false, "Stripe accepted the plan change. Access follows the confirmed subscription status.");
        }
        BusinessEntity business = businesses.findById(businessId).orElseThrow();
        if (gateway.mock()) {
            BillingCheckoutSessionEntity session = openSession(businessId, plan, billingInterval, BillingProvider.MOCK, null);
            return new CheckoutResponse(session.getId().toString(), mockCheckoutUrl(session.getId()), "mock", false, "Mock checkout is active because Stripe credentials are not configured. Confirm the simulated payment. The success page does not activate the subscription.");
        }
        String customerId = gateway.ensureCustomer(business, business.getBillingEmail());
        business.setStripeCustomerId(customerId);
        subscription.setStripeCustomerId(customerId);
        SessionLink link = createStripeSession(business, plan, billingInterval, priceId, promotionCode);
        openSession(businessId, plan, billingInterval, BillingProvider.STRIPE, link.sessionId());
        return new CheckoutResponse(link.sessionId(), link.url(), "stripe", false, "Complete payment on Stripe. Access is granted only after Stripe confirms it.");
    }

    @Transactional
    public CheckoutResponse confirmMock(UUID businessId, UUID sessionId) {
        if (!gateway.mock()) {
            throw ApiException.notFound("Mock checkout is not available.");
        }
        BillingCheckoutSessionEntity session = checkoutSessions.findByIdAndBusinessId(sessionId, businessId)
                .orElseThrow(() -> ApiException.notFound("Checkout session was not found."));
        if (session.getStatus() == CheckoutSessionStatus.COMPLETE) {
            return new CheckoutResponse(session.getId().toString(), null, "mock", true, "This simulated payment was already confirmed.");
        }
        SubscriptionEntity subscription = subscriptions.findByBusinessId(businessId).orElseThrow();
        SubscriptionPlanEntity current = plans.findById(subscription.getPlanId()).orElseThrow();
        SubscriptionPlanEntity next = plans.findById(session.getPlanId()).orElseThrow();
        Instant now = clock.instant();
        boolean downgrade = subscription.getStripeSubscriptionId() != null && next.getSortOrder() < current.getSortOrder();
        if (downgrade) {
            subscription.setPendingPlanId(next.getId());
            subscription.setPendingInterval(session.getBillingInterval());
            session.setStatus(CheckoutSessionStatus.COMPLETE);
            session.setCompletedAt(now);
            audit.record(businessId, null, "DOWNGRADE_SCHEDULED", "subscription", subscription.getId().toString(), Map.of("plan", next.getCode()));
            return new CheckoutResponse(session.getId().toString(), null, "mock", true, "Downgrade scheduled for the end of the current period. Nothing was deleted.");
        }
        subscription.setStripeCustomerId("cus_mock_" + businessId);
        subscription.setStripeSubscriptionId("sub_mock_" + businessId);
        subscription.setStripePriceId(priceId(next.getCode(), session.getBillingInterval().name()));
        subscription.setPlanId(next.getId());
        subscription.setBillingInterval(session.getBillingInterval());
        subscription.setStatus(app.taza.domain.Enums.SubscriptionStatus.ACTIVE);
        subscription.setProviderStatus("active");
        subscription.setRenewalPaymentOutstanding(false);
        subscription.setCancelAtPeriodEnd(false);
        subscription.setCurrentPeriodStart(now);
        subscription.setCurrentPeriodEnd(session.getBillingInterval() == BillingInterval.YEARLY ? now.plus(java.time.Duration.ofDays(365)) : now.plus(java.time.Duration.ofDays(31)));
        subscription.setProviderUpdatedAt(now);
        if (subscription.getActivatedAt() == null) {
            subscription.setActivatedAt(now);
        }
        subscription.setPendingPlanId(null);
        subscription.setPendingInterval(null);
        businesses.findById(businessId).ifPresent(business -> business.setStripeCustomerId(subscription.getStripeCustomerId()));
        session.setStatus(CheckoutSessionStatus.COMPLETE);
        session.setCompletedAt(now);
        InvoiceEntity invoice = new InvoiceEntity();
        invoice.setBusinessId(businessId);
        invoice.setStripeInvoiceId("in_mock_" + session.getId());
        invoice.setStatus("paid");
        invoice.setCurrency("EUR");
        long amount = session.getBillingInterval() == BillingInterval.YEARLY ? next.getYearlyPriceMinor() : next.getMonthlyPriceMinor();
        invoice.setAmountDueMinor(amount);
        invoice.setAmountPaidMinor(amount);
        invoices.save(invoice);
        audit.record(businessId, null, "MOCK_PAYMENT_CONFIRMED", "subscription", subscription.getId().toString(), Map.of("plan", next.getCode()));
        return new CheckoutResponse(session.getId().toString(), null, "mock", true, "Simulated payment confirmed. This provider cannot be used in production.");
    }

    @Transactional
    public SubscriptionView advanceMockPeriod(UUID businessId) {
        if (!gateway.mock()) {
            throw ApiException.notFound("Mock billing is not available.");
        }
        SubscriptionEntity subscription = subscriptions.findByBusinessId(businessId).orElseThrow();
        if (subscription.getPendingPlanId() != null) {
            subscription.setPlanId(subscription.getPendingPlanId());
            if (subscription.getPendingInterval() != null) {
                subscription.setBillingInterval(subscription.getPendingInterval());
            }
            subscription.setPendingPlanId(null);
            subscription.setPendingInterval(null);
            subscription.setProviderUpdatedAt(clock.instant());
        }
        return subscription(businessId);
    }

    @Transactional
    public Map<String, String> portal(UUID businessId) {
        if (gateway.mock()) {
            return Map.of("url", properties.stripe().portalReturnUrl(), "provider", "mock", "message", "Stripe Customer Portal is not configured. Manage the mock subscription in this dashboard.");
        }
        SubscriptionEntity subscription = subscriptions.findByBusinessId(businessId).orElseThrow();
        if (subscription.getStripeCustomerId() == null || subscription.getStripeCustomerId().startsWith("cus_mock_")) {
            throw new ApiException(HttpStatus.CONFLICT, "BILLING_NOT_STARTED", "Start a subscription before opening the billing portal.");
        }
        return Map.of("url", gateway.startPortal(subscription.getStripeCustomerId()), "provider", "stripe");
    }

    @Transactional(readOnly = true)
    public List<InvoiceView> invoices(UUID businessId) {
        return invoices.findByBusinessIdOrderByCreatedAtDesc(businessId).stream()
                .map(invoice -> new InvoiceView(invoice.getStripeInvoiceId(), invoice.getStatus(), invoice.getAmountDueMinor(), invoice.getAmountPaidMinor(), invoice.getCurrency(), invoice.getHostedInvoiceUrl(), invoice.getCreatedAt()))
                .toList();
    }

    @Transactional
    public SubscriptionView cancel(UUID businessId, UUID actorId) {
        SubscriptionEntity subscription = subscriptions.findByBusinessId(businessId).orElseThrow();
        if (!gateway.mock() && subscription.getStripeSubscriptionId() != null && !subscription.getStripeSubscriptionId().startsWith("sub_mock_")) {
            sync.applySnapshot(businessId, gateway.setCancelAtPeriodEnd(subscription.getStripeSubscriptionId(), true));
        } else {
            subscription.setCancelAtPeriodEnd(true);
        }
        audit.record(businessId, actorId, "CANCELLATION_REQUESTED", "subscription", subscription.getId().toString(), Map.of());
        return subscription(businessId);
    }

    @Transactional
    public SubscriptionView reactivate(UUID businessId, UUID actorId) {
        SubscriptionEntity subscription = subscriptions.findByBusinessId(businessId).orElseThrow();
        if (!subscription.isCancelAtPeriodEnd()) {
            return subscription(businessId);
        }
        if (!gateway.mock() && subscription.getStripeSubscriptionId() != null && !subscription.getStripeSubscriptionId().startsWith("sub_mock_")) {
            sync.applySnapshot(businessId, gateway.setCancelAtPeriodEnd(subscription.getStripeSubscriptionId(), false));
        } else {
            subscription.setCancelAtPeriodEnd(false);
            if (subscription.getStatus() == app.taza.domain.Enums.SubscriptionStatus.CANCELED
                    && subscription.getCurrentPeriodEnd() != null
                    && subscription.getCurrentPeriodEnd().isAfter(clock.instant())) {
                subscription.setStatus(app.taza.domain.Enums.SubscriptionStatus.ACTIVE);
            }
        }
        audit.record(businessId, actorId, "SUBSCRIPTION_REACTIVATED", "subscription", subscription.getId().toString(), Map.of());
        return subscription(businessId);
    }

    @Transactional
    public void updateProfile(UUID businessId, String legalName, String billingEmail, String taxId) {
        BusinessEntity business = businesses.findById(businessId).orElseThrow();
        if (legalName != null && !legalName.isBlank()) {
            business.setLegalName(legalName.trim());
        }
        if (billingEmail != null && !billingEmail.isBlank()) {
            business.setBillingEmail(billingEmail.trim().toLowerCase());
        }
        if (taxId != null) {
            business.setTaxId(taxId.trim());
        }
        gateway.updateCustomer(business.getStripeCustomerId(), business.getBillingEmail(), business.getLegalName() == null ? business.getName() : business.getLegalName(), business.getTaxId());
    }

    @Transactional
    public int applyDueDowngrades() {
        int applied = 0;
        Instant now = clock.instant();
        for (SubscriptionEntity subscription : subscriptions.findAll()) {
            if (subscription.getPendingPlanId() != null && subscription.getCurrentPeriodEnd() != null && !subscription.getCurrentPeriodEnd().isAfter(now)) {
                subscription.setPlanId(subscription.getPendingPlanId());
                if (subscription.getPendingInterval() != null) {
                    subscription.setBillingInterval(subscription.getPendingInterval());
                }
                subscription.setPendingPlanId(null);
                subscription.setPendingInterval(null);
                applied++;
            }
        }
        return applied;
    }

    private CheckoutResponse scheduleDowngrade(UUID businessId, UUID actorId, SubscriptionEntity subscription, SubscriptionPlanEntity plan, BillingInterval interval, String priceId) {
        subscription.setPendingPlanId(plan.getId());
        subscription.setPendingInterval(interval);
        if (!gateway.mock() && subscription.getStripeSubscriptionId() != null && !subscription.getStripeSubscriptionId().startsWith("sub_mock_")) {
            gateway.schedulePriceAtPeriodEnd(subscription.getStripeSubscriptionId(), priceId);
        }
        audit.record(businessId, actorId, "DOWNGRADE_SCHEDULED", "subscription", subscription.getId().toString(), Map.of("plan", plan.getCode()));
        return new CheckoutResponse(null, null, gateway.mock() ? "mock" : "stripe", true, "Downgrade is scheduled. Current entitlements stay until the period ends, and no programs, locations, or employees are deleted.");
    }

    private SessionLink createStripeSession(BusinessEntity business, SubscriptionPlanEntity plan, BillingInterval interval, String priceId, String promotionCode) {
        var session = gateway.startCheckout(business.getStripeCustomerId(), priceId, business.getId().toString(), plan.getCode(), interval.name(), promotionCode);
        return new SessionLink(session.getId(), session.getUrl());
    }

    private BillingCheckoutSessionEntity openSession(UUID businessId, SubscriptionPlanEntity plan, BillingInterval interval, BillingProvider provider, String stripeSessionId) {
        BillingCheckoutSessionEntity session = new BillingCheckoutSessionEntity();
        session.setBusinessId(businessId);
        session.setPlanId(plan.getId());
        session.setBillingInterval(interval);
        session.setProvider(provider);
        session.setStatus(CheckoutSessionStatus.OPEN);
        session.setStripeSessionId(stripeSessionId);
        return checkoutSessions.save(session);
    }

    private String priceId(String planCode, String interval) {
        return properties.stripe().priceFor(planCode, interval).map(TazaProperties.PriceRef::priceId).orElseGet(() -> {
            if (!gateway.mock()) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "BILLING_NOT_CONFIGURED", "The Stripe price for this plan is not configured.");
            }
            return "price_mock_" + planCode.toLowerCase() + "_" + interval.toLowerCase();
        });
    }

    private String mockCheckoutUrl(UUID sessionId) {
        return properties.urls().businessDashboard() + "/subscription/mock-checkout?session=" + sessionId;
    }

    private PlanView planView(SubscriptionPlanEntity plan) {
        return new PlanView(plan.getCode(), plan.getName(), plan.getDescription(), plan.getMonthlyPriceMinor(), plan.getYearlyPriceMinor(), plan.getCurrency(), plan.getTrialDays());
    }

    private static UsageCounter count(long used, int limit) {
        return new UsageCounter(used, limit);
    }

    public record PlanView(String code, String name, String description, long monthlyPriceMinor, long yearlyPriceMinor, String currency, int trialDays) {}
    public record SubscriptionView(String planCode, String planName, String status, String providerStatus, String accessSource, boolean loyaltyOperationsAllowed, String message, String interval, Instant trialEnd, Instant currentPeriodEnd, boolean cancelAtPeriodEnd, boolean renewalPaymentOutstanding, String pendingPlanCode, String pendingInterval, String provider) {}
    public record EntitlementView(List<EntitlementService.FeatureDecision> features, Map<String, Integer> limits, SubscriptionView subscription) {}
    public record UsageCounter(long used, int limit) {}
    public record UsageView(UsageCounter programs, UsageCounter employees, UsageCounter locations, UsageCounter walletUpdatesThisMonth, boolean limitsResolutionRequired) {}
    public record CheckoutResponse(String sessionId, String url, String provider, boolean scheduled, String message) {}
    public record InvoiceView(String id, String status, long amountDueMinor, long amountPaidMinor, String currency, String hostedInvoiceUrl, Instant createdAt) {}
    private record SessionLink(String sessionId, String url) {}
}
