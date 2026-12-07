package app.taza.billing;

import app.taza.security.AuthPrincipal;
import app.taza.tenant.TenantContext;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BillingController {

    private final BillingService billing;

    public BillingController(BillingService billing) {
        this.billing = billing;
    }

    @GetMapping("/api/v1/billing/plans")
    public List<BillingService.PlanView> plans() {
        return billing.listPlans();
    }

    @GetMapping("/api/v1/billing/subscription")
    public BillingService.SubscriptionView subscription() {
        return billing.subscription(TenantContext.require().businessId());
    }

    @GetMapping("/api/v1/billing/entitlements")
    public BillingService.EntitlementView entitlements() {
        return billing.entitlements(TenantContext.require().businessId());
    }

    @GetMapping("/api/v1/billing/usage")
    public BillingService.UsageView usage() {
        return billing.usage(TenantContext.require().businessId());
    }

    @GetMapping("/api/v1/billing/invoices")
    public List<BillingService.InvoiceView> invoices() {
        return billing.invoices(TenantContext.require().businessId());
    }

    @PostMapping("/api/v1/billing/checkout")
    public BillingService.CheckoutResponse checkout(@AuthenticationPrincipal AuthPrincipal principal, @RequestBody CheckoutRequest request) {
        return billing.checkout(TenantContext.require().businessId(), principal.userId(), request.planCode(), request.interval(), request.promotionCode());
    }

    @PostMapping("/api/v1/billing/portal")
    public Map<String, String> portal() {
        return billing.portal(TenantContext.require().businessId());
    }

    @PostMapping("/api/v1/billing/cancel")
    public BillingService.SubscriptionView cancel(@AuthenticationPrincipal AuthPrincipal principal) {
        return billing.cancel(TenantContext.require().businessId(), principal.userId());
    }

    @PostMapping("/api/v1/billing/reactivate")
    public BillingService.SubscriptionView reactivate(@AuthenticationPrincipal AuthPrincipal principal) {
        return billing.reactivate(TenantContext.require().businessId(), principal.userId());
    }

    @PatchMapping("/api/v1/billing/profile")
    public Map<String, String> profile(@RequestBody ProfileRequest request) {
        billing.updateProfile(TenantContext.require().businessId(), request.legalName(), request.billingEmail(), request.taxId());
        return Map.of("status", "saved");
    }

    @PostMapping("/api/v1/billing/mock/confirm")
    public BillingService.CheckoutResponse confirmMock(@RequestBody MockRequest request) {
        return billing.confirmMock(TenantContext.require().businessId(), UUID.fromString(request.sessionId()));
    }

    @PostMapping("/api/v1/billing/mock/advance")
    public BillingService.SubscriptionView advanceMock() {
        return billing.advanceMockPeriod(TenantContext.require().businessId());
    }

    public record CheckoutRequest(@NotBlank String planCode, @NotBlank String interval, String promotionCode) {}
    public record ProfileRequest(String legalName, String billingEmail, String taxId) {}
    public record MockRequest(@NotBlank String sessionId) {}
}
