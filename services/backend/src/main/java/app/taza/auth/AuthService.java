package app.taza.auth;

import app.taza.audit.AuditService;
import app.taza.common.ApiException;
import app.taza.common.Json;
import app.taza.common.Tokens;
import app.taza.config.TazaProperties;
import app.taza.domain.BusinessEntity;
import app.taza.domain.BusinessLocationEntity;
import app.taza.domain.Enums.AccountStatus;
import app.taza.domain.Enums.BusinessStatus;
import app.taza.domain.Enums.LocationStatus;
import app.taza.domain.Enums.MembershipRole;
import app.taza.domain.Enums.MembershipStatus;
import app.taza.domain.Enums.ProgramStatus;
import app.taza.domain.Enums.ProgramType;
import app.taza.domain.Enums.ResetBehavior;
import app.taza.domain.Enums.SubscriptionStatus;
import app.taza.domain.LoyaltyProgramEntity;
import app.taza.domain.MembershipEntity;
import app.taza.domain.PasswordResetTokenEntity;
import app.taza.domain.RefreshTokenEntity;
import app.taza.domain.SubscriptionEntity;
import app.taza.domain.SubscriptionPlanEntity;
import app.taza.domain.UserEntity;
import app.taza.mail.MailService;
import app.taza.repo.BusinessRepository;
import app.taza.repo.LocationRepository;
import app.taza.repo.LoyaltyProgramRepository;
import app.taza.repo.MembershipRepository;
import app.taza.repo.PasswordResetTokenRepository;
import app.taza.repo.RefreshTokenRepository;
import app.taza.repo.SubscriptionPlanRepository;
import app.taza.repo.SubscriptionRepository;
import app.taza.repo.UserRepository;
import app.taza.security.JwtService;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final BusinessRepository businesses;
    private final MembershipRepository memberships;
    private final LocationRepository locations;
    private final LoyaltyProgramRepository programs;
    private final SubscriptionPlanRepository plans;
    private final SubscriptionRepository subscriptions;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MailService mail;
    private final AuditService audit;
    private final TazaProperties properties;
    private final Clock clock;

    public AuthService(
            UserRepository users,
            BusinessRepository businesses,
            MembershipRepository memberships,
            LocationRepository locations,
            LoyaltyProgramRepository programs,
            SubscriptionPlanRepository plans,
            SubscriptionRepository subscriptions,
            RefreshTokenRepository refreshTokens,
            PasswordResetTokenRepository resetTokens,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            MailService mail,
            AuditService audit,
            TazaProperties properties,
            Clock clock) {
        this.users = users;
        this.businesses = businesses;
        this.memberships = memberships;
        this.locations = locations;
        this.programs = programs;
        this.plans = plans;
        this.subscriptions = subscriptions;
        this.refreshTokens = refreshTokens;
        this.resetTokens = resetTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.mail = mail;
        this.audit = audit;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public AuthResult register(String fullName, String email, String password, String businessName, String timezone, String country, String planCode) {
        validatePassword(password);
        String normalized = normalizeEmail(email);
        if (users.findByEmailIgnoreCase(normalized).isPresent()) {
            throw ApiException.conflict("EMAIL_IN_USE", "An account with this email already exists.");
        }
        SubscriptionPlanEntity plan = plans.findByCode(planCode == null || planCode.isBlank() ? "ESSENTIAL" : planCode.toUpperCase(Locale.ROOT))
                .filter(SubscriptionPlanEntity::isActive)
                .orElseThrow(() -> ApiException.badRequest("PLAN_NOT_FOUND", "Choose Essential, Pro, or Business."));

        UserEntity user = new UserEntity();
        user.setEmail(normalized);
        user.setFullName(fullName.trim());
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setStatus(AccountStatus.ACTIVE);
        users.save(user);

        BusinessEntity business = new BusinessEntity();
        business.setName(businessName.trim());
        business.setSlug(uniqueSlug(Tokens.slug(businessName)));
        business.setTimezone(timezone == null || timezone.isBlank() ? "Europe/Berlin" : timezone.trim());
        business.setCurrency("EUR");
        business.setCountry(country == null || country.isBlank() ? "DE" : country.trim().toUpperCase(Locale.ROOT));
        business.setStatus(BusinessStatus.ACTIVE);
        business.setBillingEmail(normalized);
        business.setLimitsResolutionRequired(false);
        businesses.save(business);

        MembershipEntity membership = new MembershipEntity();
        membership.setBusinessId(business.getId());
        membership.setUserId(user.getId());
        membership.setRole(MembershipRole.BUSINESS_OWNER);
        membership.setStatus(MembershipStatus.ACTIVE);
        memberships.save(membership);

        BusinessLocationEntity location = new BusinessLocationEntity();
        location.setBusinessId(business.getId());
        location.setName("Main");
        location.setCountry(business.getCountry());
        location.setTimezone(business.getTimezone());
        location.setStatus(LocationStatus.ACTIVE);
        locations.save(location);

        LoyaltyProgramEntity program = new LoyaltyProgramEntity();
        program.setBusinessId(business.getId());
        program.setLocationId(location.getId());
        program.setName("Loyalty");
        program.setPublicSlug(uniqueProgramSlug(business.getSlug()));
        program.setDescription("Collect stamps and unlock a reward.");
        program.setTerms("One stamp can be issued per qualifying purchase, subject to the program rules.");
        program.setProgramType(ProgramType.STAMPS);
        program.setStatus(ProgramStatus.ACTIVE);
        program.setRewardName("Reward");
        program.setRewardDescription("A configured reward.");
        program.setStampsRequired(10);
        program.setMinPurchaseAmountMinor(0);
        program.setCurrency("EUR");
        program.setResetBehavior(ResetBehavior.ROLLOVER);
        program.setWelcomeStamps(0);
        program.setDesignJson(defaultDesign());
        programs.save(program);

        Instant now = clock.instant();
        SubscriptionEntity subscription = new SubscriptionEntity();
        subscription.setBusinessId(business.getId());
        subscription.setPlanId(plan.getId());
        subscription.setStatus(SubscriptionStatus.TRIALING);
        subscription.setTrialStartedAt(now);
        int trialDays = properties.stripe().trialDays() > 0 ? properties.stripe().trialDays() : plan.getTrialDays();
        subscription.setTrialEnd(now.plus(java.time.Duration.ofDays(trialDays)));
        subscription.setCancelAtPeriodEnd(false);
        subscription.setRenewalPaymentOutstanding(false);
        subscriptions.save(subscription);

        audit.record(business.getId(), user.getId(), "BUSINESS_REGISTERED", "business", business.getId().toString(), Map.of("plan", plan.getCode()));
        return issue(user);
    }

    @Transactional
    public AuthResult login(String email, String password) {
        UserEntity user = users.findByEmailIgnoreCase(normalizeEmail(email))
                .orElseThrow(() -> ApiException.unauthorized("Email or password is incorrect."));
        if (user.getStatus() != AccountStatus.ACTIVE || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw ApiException.unauthorized("Email or password is incorrect.");
        }
        return issue(user);
    }

    @Transactional
    public AuthResult refresh(String rawRefreshToken) {
        RefreshTokenEntity current = refreshTokens.findByTokenHash(Tokens.sha256(rawRefreshToken)).orElse(null);
        if (current == null) {
            throw ApiException.unauthorized("Refresh token is not valid.");
        }
        if (current.getRevokedAt() != null) {
            revokeFamily(current.getFamilyId());
            throw ApiException.unauthorized("Refresh token was already used. Sign in again.");
        }
        if (current.getExpiresAt().isBefore(clock.instant())) {
            throw ApiException.unauthorized("Refresh token has expired.");
        }
        UserEntity user = users.findById(current.getUserId()).orElseThrow(() -> ApiException.unauthorized("Account is not available."));
        current.setRevokedAt(clock.instant());
        String raw = Tokens.randomUrlToken();
        current.setReplacedByHash(Tokens.sha256(raw));
        refreshTokens.save(current);
        saveRefresh(user.getId(), current.getFamilyId(), raw);
        return new AuthResult(jwtService.accessToken(user.getId()), raw, jwtService.accessTtlSeconds(), userView(user), membershipViews(user.getId()));
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokens.findByTokenHash(Tokens.sha256(rawRefreshToken)).ifPresent(token -> {
            token.setRevokedAt(clock.instant());
            refreshTokens.save(token);
        });
    }

    @Transactional
    public void forgotPassword(String email) {
        users.findByEmailIgnoreCase(normalizeEmail(email)).ifPresent(user -> {
            String raw = Tokens.randomUrlToken();
            PasswordResetTokenEntity token = new PasswordResetTokenEntity();
            token.setUserId(user.getId());
            token.setTokenHash(Tokens.sha256(raw));
            token.setExpiresAt(clock.instant().plus(java.time.Duration.ofHours(2)));
            resetTokens.save(token);
            String link = properties.urls().businessDashboard() + "/reset-password?token=" + raw;
            mail.send(user.getEmail(), "Reset your TAZA password", "Use this link within two hours to choose a new password:\n" + link);
        });
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        validatePassword(newPassword);
        PasswordResetTokenEntity token = resetTokens.findByTokenHash(Tokens.sha256(rawToken))
                .orElseThrow(() -> ApiException.badRequest("RESET_TOKEN_INVALID", "This reset link is not valid."));
        if (token.getUsedAt() != null || token.getExpiresAt().isBefore(clock.instant())) {
            throw ApiException.badRequest("RESET_TOKEN_INVALID", "This reset link is not valid.");
        }
        UserEntity user = users.findById(token.getUserId()).orElseThrow(() -> ApiException.notFound("Account was not found."));
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        token.setUsedAt(clock.instant());
        refreshTokens.findByUserId(user.getId()).forEach(refresh -> {
            if (refresh.getRevokedAt() == null) {
                refresh.setRevokedAt(clock.instant());
            }
        });
    }

    @Transactional(readOnly = true)
    public AuthResult.Profile profile(UUID userId) {
        UserEntity user = users.findById(userId).orElseThrow(() -> ApiException.notFound("Account was not found."));
        return new AuthResult.Profile(userView(user), membershipViews(userId));
    }

    private AuthResult issue(UserEntity user) {
        String raw = Tokens.randomUrlToken();
        saveRefresh(user.getId(), UUID.randomUUID(), raw);
        return new AuthResult(jwtService.accessToken(user.getId()), raw, jwtService.accessTtlSeconds(), userView(user), membershipViews(user.getId()));
    }

    private void saveRefresh(UUID userId, UUID familyId, String raw) {
        RefreshTokenEntity token = new RefreshTokenEntity();
        token.setUserId(userId);
        token.setFamilyId(familyId);
        token.setTokenHash(Tokens.sha256(raw));
        token.setExpiresAt(clock.instant().plus(properties.jwt().refreshTtl()));
        refreshTokens.save(token);
    }

    private void revokeFamily(UUID familyId) {
        Instant now = clock.instant();
        refreshTokens.findByFamilyId(familyId).forEach(token -> {
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(now);
            }
        });
    }

    private String uniqueSlug(String base) {
        String slug = base;
        int suffix = 2;
        while (businesses.existsBySlug(slug)) {
            slug = base + "-" + suffix++;
        }
        return slug;
    }

    private String uniqueProgramSlug(String businessSlug) {
        String slug = businessSlug + "-loyalty";
        int suffix = 2;
        while (programs.existsByPublicSlug(slug)) {
            slug = businessSlug + "-loyalty-" + suffix++;
        }
        return slug;
    }

    private List<AuthResult.MembershipView> membershipViews(UUID userId) {
        return memberships.findByUserIdAndStatus(userId, MembershipStatus.ACTIVE).stream().map(membership -> {
            BusinessEntity business = businesses.findById(membership.getBusinessId()).orElseThrow();
            return new AuthResult.MembershipView(business.getId(), business.getName(), business.getSlug(), membership.getRole().name());
        }).toList();
    }

    private AuthResult.UserView userView(UserEntity user) {
        return new AuthResult.UserView(user.getId(), user.getEmail(), user.getFullName(), user.getPlatformRole() == null ? null : user.getPlatformRole().name());
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public static void validatePassword(String password) {
        if (password == null || password.length() < 10 || !password.chars().anyMatch(Character::isLetter) || !password.chars().anyMatch(Character::isDigit)) {
            throw ApiException.badRequest("WEAK_PASSWORD", "Use at least 10 characters with a letter and a number.");
        }
    }

    public static String defaultDesign() {
        Map<String, Object> design = new LinkedHashMap<>();
        design.put("template", "standard");
        design.put("backgroundColor", "#183D35");
        design.put("foregroundColor", "#FFFFFF");
        design.put("labelColor", "#E9EFEC");
        design.put("stampIcon", "circle");
        design.put("logoAssetId", null);
        design.put("stripAssetId", null);
        design.put("showTazaBranding", true);
        return Json.write(design);
    }

    public record AuthResult(String accessToken, String refreshToken, long expiresInSeconds, UserView user, List<MembershipView> memberships) {
        public record UserView(UUID id, String email, String fullName, String platformRole) {}
        public record MembershipView(UUID businessId, String businessName, String slug, String role) {}
        public record Profile(UserView user, List<MembershipView> memberships) {}
    }
}
