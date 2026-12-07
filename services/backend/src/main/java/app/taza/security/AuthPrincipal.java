package app.taza.security;

import java.util.UUID;

public record AuthPrincipal(UUID userId, String type, UUID customerId, UUID businessId) {

    public static AuthPrincipal staff(UUID userId) {
        return new AuthPrincipal(userId, "access", null, null);
    }

    public static AuthPrincipal customer(UUID customerId, UUID businessId) {
        return new AuthPrincipal(customerId, "customer", customerId, businessId);
    }
}
