package app.taza.tenant;

import app.taza.common.ApiException;
import app.taza.domain.Enums.MembershipRole;
import java.util.Arrays;
import java.util.UUID;

public final class TenantContext {

    private static final ThreadLocal<Tenant> CURRENT = new ThreadLocal<>();

    private TenantContext() {}

    public static void set(Tenant tenant) {
        CURRENT.set(tenant);
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static Tenant require() {
        Tenant tenant = CURRENT.get();
        if (tenant == null || tenant.businessId() == null) {
            throw ApiException.badRequest("BUSINESS_REQUIRED", "Choose a business before continuing.");
        }
        return tenant;
    }

    public static Tenant requireRole(MembershipRole... allowed) {
        Tenant tenant = require();
        if (tenant.role() == null || Arrays.stream(allowed).noneMatch(role -> role == tenant.role())) {
            throw ApiException.forbidden("FORBIDDEN", "Your role cannot perform this action.");
        }
        return tenant;
    }

    public record Tenant(UUID businessId, MembershipRole role, UUID userId, UUID customerId) {}
}
