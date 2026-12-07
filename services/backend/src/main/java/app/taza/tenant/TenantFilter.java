package app.taza.tenant;

import app.taza.domain.Enums.MembershipStatus;
import app.taza.domain.Enums.PlatformRole;
import app.taza.domain.MembershipEntity;
import app.taza.domain.UserEntity;
import app.taza.repo.MembershipRepository;
import app.taza.repo.UserRepository;
import app.taza.security.AuthPrincipal;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class TenantFilter extends OncePerRequestFilter {

    private final UserRepository users;
    private final MembershipRepository memberships;

    public TenantFilter(UserRepository users, MembershipRepository memberships) {
        this.users = users;
        this.memberships = memberships;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String path = request.getRequestURI();
            if (isPublic(path) || SecurityContextHolder.getContext().getAuthentication() == null
                    || !(SecurityContextHolder.getContext().getAuthentication().getPrincipal() instanceof AuthPrincipal)) {
                filterChain.doFilter(request, response);
                return;
            }
            AuthPrincipal principal = (AuthPrincipal) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
            if (path.startsWith("/api/v1/admin")) {
                UserEntity user = users.findById(principal.userId()).orElse(null);
                if (user == null || user.getPlatformRole() != PlatformRole.PLATFORM_ADMIN) {
                    deny(response, 403, "FORBIDDEN", "Platform administrator access is required.");
                    return;
                }
                replaceAuthorities(principal, "PLATFORM_ADMIN");
                filterChain.doFilter(request, response);
                return;
            }
            if ("customer".equals(principal.type())) {
                if (principal.businessId() == null) {
                    deny(response, 401, "UNAUTHENTICATED", "Customer session is not valid.");
                    return;
                }
                TenantContext.set(new TenantContext.Tenant(principal.businessId(), null, null, principal.customerId()));
                replaceAuthorities(principal, "CUSTOMER");
                filterChain.doFilter(request, response);
                return;
            }
            List<MembershipEntity> active = memberships.findByUserIdAndStatus(principal.userId(), MembershipStatus.ACTIVE);
            String header = request.getHeader("X-Business-Id");
            UUID businessId;
            if (header != null && !header.isBlank()) {
                try {
                    businessId = UUID.fromString(header.trim());
                } catch (IllegalArgumentException exception) {
                    deny(response, 400, "BUSINESS_REQUIRED", "X-Business-Id is not a valid identifier.");
                    return;
                }
            } else if (active.size() == 1) {
                businessId = active.getFirst().getBusinessId();
            } else if (active.isEmpty()) {
                deny(response, 403, "TENANT_FORBIDDEN", "This account is not a member of a business.");
                return;
            } else {
                deny(response, 400, "BUSINESS_REQUIRED", "Send X-Business-Id to choose which business to use.");
                return;
            }
            MembershipEntity membership = active.stream()
                    .filter(item -> item.getBusinessId().equals(businessId))
                    .findFirst()
                    .orElse(null);
            if (membership == null) {
                deny(response, 403, "TENANT_FORBIDDEN", "You are not a member of this business.");
                return;
            }
            TenantContext.set(new TenantContext.Tenant(businessId, membership.getRole(), principal.userId(), null));
            replaceAuthorities(principal, membership.getRole().name());
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private void replaceAuthorities(AuthPrincipal principal, String authority) {
        var authentication = new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority(authority)));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private boolean isPublic(String path) {
        return path.startsWith("/api/v1/auth/")
                || path.startsWith("/api/v1/public/")
                || path.startsWith("/api/v1/webhooks/")
                || path.startsWith("/wallet/apple/")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/actuator")
                || path.equals("/api/v1/health")
                || path.startsWith("/api/v1/assets/");
    }

    private void deny(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":{\"code\":\"" + code + "\",\"message\":\"" + message + "\",\"details\":{}}}");
    }
}
