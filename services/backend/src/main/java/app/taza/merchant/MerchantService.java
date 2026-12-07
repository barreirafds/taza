package app.taza.merchant;

import app.taza.audit.AuditService;
import app.taza.auth.AuthService;
import app.taza.billing.EntitlementService;
import app.taza.billing.SubscriptionAccessService;
import app.taza.common.ApiException;
import app.taza.common.Json;
import app.taza.common.Tokens;
import app.taza.domain.BusinessEntity;
import app.taza.domain.BusinessLocationEntity;
import app.taza.domain.CampaignEntity;
import app.taza.domain.CampaignRuleEntity;
import app.taza.domain.CustomerEntity;
import app.taza.domain.EmployeePermissionEntity;
import app.taza.domain.Enums.AccountStatus;
import app.taza.domain.Enums.CampaignStatus;
import app.taza.domain.Enums.CampaignType;
import app.taza.domain.Enums.LocationStatus;
import app.taza.domain.Enums.MembershipRole;
import app.taza.domain.Enums.MembershipStatus;
import app.taza.domain.Enums.ProgramStatus;
import app.taza.domain.Enums.ProgramType;
import app.taza.domain.Enums.ResetBehavior;
import app.taza.domain.Enums.SupportPriority;
import app.taza.domain.Enums.SupportStatus;
import app.taza.domain.LoyaltyProgramEntity;
import app.taza.domain.MembershipEntity;
import app.taza.domain.StoredAssetEntity;
import app.taza.domain.SupportCaseEntity;
import app.taza.domain.UserEntity;
import app.taza.repo.BusinessRepository;
import app.taza.repo.CampaignRepository;
import app.taza.repo.CampaignRuleRepository;
import app.taza.repo.CustomerRepository;
import app.taza.repo.EmployeePermissionRepository;
import app.taza.repo.LocationRepository;
import app.taza.repo.LoyaltyCardRepository;
import app.taza.repo.LoyaltyProgramRepository;
import app.taza.repo.LoyaltyTransactionRepository;
import app.taza.repo.MembershipRepository;
import app.taza.repo.NotificationRepository;
import app.taza.repo.RewardRepository;
import app.taza.repo.StoredAssetRepository;
import app.taza.repo.SupportCaseRepository;
import app.taza.repo.UserRepository;
import app.taza.tenant.TenantContext;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;

@Service
public class MerchantService {

    private static final Set<String> IMPLEMENTED_CAMPAIGNS = Set.of("WELCOME_REWARD", "DOUBLE_STAMPS", "HAPPY_HOUR");
    private static final Map<String, String> CAMPAIGN_FEATURES = Map.of(
            "WELCOME_REWARD", "marketing.welcome_reward",
            "DOUBLE_STAMPS", "marketing.double_stamps",
            "HAPPY_HOUR", "marketing.happy_hour",
            "BIRTHDAY_REWARD", "marketing.birthday_rewards",
            "SEASONAL", "marketing.seasonal",
            "CUSTOMER_RECOVERY", "marketing.customer_recovery",
            "REFERRAL", "marketing.referrals",
            "VIP", "marketing.vip");

    private final BusinessRepository businesses;
    private final LocationRepository locations;
    private final MembershipRepository memberships;
    private final UserRepository users;
    private final EmployeePermissionRepository permissions;
    private final LoyaltyProgramRepository programs;
    private final CustomerRepository customers;
    private final LoyaltyCardRepository cards;
    private final LoyaltyTransactionRepository transactions;
    private final RewardRepository rewards;
    private final CampaignRepository campaigns;
    private final CampaignRuleRepository rules;
    private final NotificationRepository notifications;
    private final SupportCaseRepository supportCases;
    private final StoredAssetRepository assets;
    private final SubscriptionAccessService access;
    private final EntitlementService entitlements;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;
    private final String storageDirectory;
    private final String publicBaseUrl;

    public MerchantService(
            BusinessRepository businesses,
            LocationRepository locations,
            MembershipRepository memberships,
            UserRepository users,
            EmployeePermissionRepository permissions,
            LoyaltyProgramRepository programs,
            CustomerRepository customers,
            LoyaltyCardRepository cards,
            LoyaltyTransactionRepository transactions,
            RewardRepository rewards,
            CampaignRepository campaigns,
            CampaignRuleRepository rules,
            NotificationRepository notifications,
            SupportCaseRepository supportCases,
            StoredAssetRepository assets,
            SubscriptionAccessService access,
            EntitlementService entitlements,
            PasswordEncoder passwordEncoder,
            AuditService audit,
            @Value("${taza.storage.directory}") String storageDirectory,
            @Value("${taza.storage.public-base-url}") String publicBaseUrl) {
        this.businesses = businesses;
        this.locations = locations;
        this.memberships = memberships;
        this.users = users;
        this.permissions = permissions;
        this.programs = programs;
        this.customers = customers;
        this.cards = cards;
        this.transactions = transactions;
        this.rewards = rewards;
        this.campaigns = campaigns;
        this.rules = rules;
        this.notifications = notifications;
        this.supportCases = supportCases;
        this.assets = assets;
        this.access = access;
        this.entitlements = entitlements;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
        this.storageDirectory = storageDirectory;
        this.publicBaseUrl = publicBaseUrl;
    }

    @Transactional(readOnly = true)
    public BusinessEntity business() {
        return businesses.findById(TenantContext.require().businessId()).orElseThrow();
    }

    @Transactional
    public BusinessEntity updateBusiness(String name, String supportEmail, String brandColor) {
        TenantContext.requireRole(MembershipRole.BUSINESS_OWNER, MembershipRole.BUSINESS_MANAGER);
        BusinessEntity business = business();
        if (name != null && !name.isBlank()) {
            business.setName(name.trim());
        }
        if (supportEmail != null) {
            business.setSupportEmail(supportEmail.trim());
        }
        if (brandColor != null) {
            if (!entitlements.decide(business.getId(), "branding.custom_colors").allowed()) {
                throw ApiException.forbidden("FEATURE_UNAVAILABLE", "Custom colors require a higher plan.");
            }
            business.setBrandColor(brandColor);
        }
        return business;
    }

    @Transactional(readOnly = true)
    public List<BusinessLocationEntity> locations() {
        return locations.findByBusinessIdOrderByCreatedAtAsc(TenantContext.require().businessId());
    }

    @Transactional
    public BusinessLocationEntity createLocation(String name, String address, String city) {
        TenantContext.Tenant tenant = TenantContext.requireRole(MembershipRole.BUSINESS_OWNER, MembershipRole.BUSINESS_MANAGER);
        access.requireLoyalty(tenant.businessId());
        long active = locations.countByBusinessIdAndStatus(tenant.businessId(), LocationStatus.ACTIVE);
        if (active >= entitlements.limit(tenant.businessId(), "locations.active")) {
            throw ApiException.forbidden("LIMIT_EXCEEDED", "This plan has no remaining location allowance.");
        }
        if (active >= 1) {
            entitlements.requireFeature(tenant.businessId(), "locations.multiple");
        }
        BusinessEntity business = businesses.findById(tenant.businessId()).orElseThrow();
        BusinessLocationEntity location = new BusinessLocationEntity();
        location.setBusinessId(tenant.businessId());
        location.setName(name.trim());
        location.setAddressLine(address);
        location.setCity(city);
        location.setCountry(business.getCountry());
        location.setTimezone(business.getTimezone());
        location.setStatus(LocationStatus.ACTIVE);
        return locations.save(location);
    }

    @Transactional
    public BusinessLocationEntity disableLocation(UUID id) {
        TenantContext.requireRole(MembershipRole.BUSINESS_OWNER, MembershipRole.BUSINESS_MANAGER);
        BusinessLocationEntity location = locations.findByIdAndBusinessId(id, TenantContext.require().businessId())
                .orElseThrow(() -> ApiException.notFound("Location was not found."));
        location.setStatus(LocationStatus.DISABLED);
        return location;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> employees() {
        UUID businessId = TenantContext.require().businessId();
        return memberships.findByBusinessIdOrderByCreatedAtAsc(businessId).stream().map(membership -> {
            UserEntity user = users.findById(membership.getUserId()).orElseThrow();
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("membershipId", membership.getId());
            view.put("userId", user.getId());
            view.put("fullName", user.getFullName());
            view.put("email", user.getEmail());
            view.put("role", membership.getRole().name());
            view.put("status", membership.getStatus().name());
            view.put("permissions", permissions.findByMembershipId(membership.getId()).stream()
                    .map(permission -> Map.of("key", permission.getPermissionKey(), "allowed", permission.isAllowed())).toList());
            return view;
        }).toList();
    }

    @Transactional
    public Map<String, Object> addEmployee(String fullName, String email, String password, String role, Map<String, Boolean> permissionFlags) {
        TenantContext.Tenant tenant = TenantContext.requireRole(MembershipRole.BUSINESS_OWNER, MembershipRole.BUSINESS_MANAGER);
        access.requireLoyalty(tenant.businessId());
        MembershipRole membershipRole = MembershipRole.valueOf(role);
        if (membershipRole == MembershipRole.BUSINESS_OWNER) {
            throw ApiException.badRequest("ROLE_NOT_ALLOWED", "The owner role cannot be assigned here.");
        }
        long staff = memberships.countByBusinessIdAndRoleNotAndStatus(tenant.businessId(), MembershipRole.BUSINESS_OWNER, MembershipStatus.ACTIVE);
        if (staff >= entitlements.limit(tenant.businessId(), "staff.employees")) {
            throw ApiException.forbidden("LIMIT_EXCEEDED", "This plan has no remaining employee allowance.");
        }
        AuthService.validatePassword(password);
        UserEntity user = users.findByEmailIgnoreCase(email.trim().toLowerCase(Locale.ROOT)).orElseGet(() -> {
            UserEntity created = new UserEntity();
            created.setEmail(email.trim().toLowerCase(Locale.ROOT));
            created.setFullName(fullName.trim());
            created.setPasswordHash(passwordEncoder.encode(password));
            created.setStatus(AccountStatus.ACTIVE);
            return users.save(created);
        });
        if (memberships.findByBusinessIdAndUserId(tenant.businessId(), user.getId()).isPresent()) {
            throw ApiException.conflict("ALREADY_MEMBER", "This person is already on the team.");
        }
        MembershipEntity membership = new MembershipEntity();
        membership.setBusinessId(tenant.businessId());
        membership.setUserId(user.getId());
        membership.setRole(membershipRole);
        membership.setStatus(MembershipStatus.ACTIVE);
        memberships.save(membership);
        if (permissionFlags != null && !permissionFlags.isEmpty()) {
            entitlements.requireFeature(tenant.businessId(), "staff.custom_permissions");
            permissionFlags.forEach((key, allowed) -> {
                EmployeePermissionEntity permission = new EmployeePermissionEntity();
                permission.setMembershipId(membership.getId());
                permission.setPermissionKey(key);
                permission.setAllowed(Boolean.TRUE.equals(allowed));
                permissions.save(permission);
            });
        }
        audit.record(tenant.businessId(), tenant.userId(), "EMPLOYEE_ADDED", "membership", membership.getId().toString(), Map.of("role", role));
        return Map.of("membershipId", membership.getId(), "email", user.getEmail());
    }

    @Transactional
    public void disableEmployee(UUID membershipId) {
        TenantContext.Tenant tenant = TenantContext.requireRole(MembershipRole.BUSINESS_OWNER);
        MembershipEntity membership = memberships.findById(membershipId).filter(item -> item.getBusinessId().equals(tenant.businessId()))
                .orElseThrow(() -> ApiException.notFound("Employee was not found."));
        if (membership.getRole() == MembershipRole.BUSINESS_OWNER) {
            throw ApiException.badRequest("OWNER_REQUIRED", "The owner account cannot be disabled here.");
        }
        membership.setStatus(MembershipStatus.DISABLED);
    }

    @Transactional(readOnly = true)
    public List<LoyaltyProgramEntity> programs() {
        return programs.findByBusinessIdOrderByCreatedAtAsc(TenantContext.require().businessId());
    }

    @Transactional
    public LoyaltyProgramEntity createProgram(String name, String rewardName, int stampsRequired, long minPurchase, Integer maxPerDay, String reset) {
        TenantContext.Tenant tenant = TenantContext.requireRole(MembershipRole.BUSINESS_OWNER, MembershipRole.BUSINESS_MANAGER);
        access.requireLoyalty(tenant.businessId());
        entitlements.requireFeature(tenant.businessId(), "loyalty.stamps");
        long active = programs.countByBusinessIdAndStatus(tenant.businessId(), ProgramStatus.ACTIVE);
        if (active >= entitlements.limit(tenant.businessId(), "programs.active")) {
            throw ApiException.forbidden("LIMIT_EXCEEDED", "This plan has no remaining loyalty program allowance.");
        }
        BusinessEntity business = businesses.findById(tenant.businessId()).orElseThrow();
        LoyaltyProgramEntity program = new LoyaltyProgramEntity();
        program.setBusinessId(tenant.businessId());
        program.setName(name.trim());
        program.setPublicSlug(uniqueSlug(Tokens.slug(business.getSlug() + "-" + name)));
        program.setProgramType(ProgramType.STAMPS);
        program.setStatus(ProgramStatus.ACTIVE);
        program.setRewardName(rewardName.trim());
        program.setStampsRequired(stampsRequired);
        program.setMinPurchaseAmountMinor(minPurchase);
        program.setCurrency(business.getCurrency());
        program.setMaxStampsPerDay(maxPerDay);
        program.setResetBehavior(ResetBehavior.valueOf(reset == null ? "ROLLOVER" : reset));
        program.setWelcomeStamps(0);
        program.setDesignJson(AuthService.defaultDesign());
        program.setTerms("Stamps follow the configured purchase rules and merchant timezone.");
        if (locations.countByBusinessIdAndStatus(tenant.businessId(), LocationStatus.ACTIVE) == 1) {
            program.setLocationId(locations.findByBusinessIdOrderByCreatedAtAsc(tenant.businessId()).getFirst().getId());
        }
        return programs.save(program);
    }

    @Transactional
    public LoyaltyProgramEntity updateProgram(UUID id, Map<String, Object> patch) {
        TenantContext.Tenant tenant = TenantContext.requireRole(MembershipRole.BUSINESS_OWNER, MembershipRole.BUSINESS_MANAGER);
        access.requireLoyalty(tenant.businessId());
        LoyaltyProgramEntity program = programs.findByIdAndBusinessId(id, tenant.businessId()).orElseThrow(() -> ApiException.notFound("Program was not found."));
        if (patch.containsKey("name")) program.setName(String.valueOf(patch.get("name")));
        if (patch.containsKey("rewardName")) program.setRewardName(String.valueOf(patch.get("rewardName")));
        if (patch.containsKey("rewardDescription")) program.setRewardDescription(String.valueOf(patch.get("rewardDescription")));
        if (patch.containsKey("description")) program.setDescription(String.valueOf(patch.get("description")));
        if (patch.containsKey("terms")) program.setTerms(String.valueOf(patch.get("terms")));
        if (patch.containsKey("stampsRequired")) program.setStampsRequired(((Number) patch.get("stampsRequired")).intValue());
        if (patch.containsKey("minPurchaseAmountMinor")) program.setMinPurchaseAmountMinor(((Number) patch.get("minPurchaseAmountMinor")).longValue());
        if (patch.containsKey("maxStampsPerDay")) {
            Object value = patch.get("maxStampsPerDay");
            program.setMaxStampsPerDay(value == null ? null : ((Number) value).intValue());
        }
        if (patch.containsKey("rewardExpiresDays")) {
            Object value = patch.get("rewardExpiresDays");
            program.setRewardExpiresDays(value == null ? null : ((Number) value).intValue());
        }
        if (patch.containsKey("resetBehavior")) program.setResetBehavior(ResetBehavior.valueOf(String.valueOf(patch.get("resetBehavior"))));
        if (patch.containsKey("welcomeStamps")) {
            entitlements.requireFeature(tenant.businessId(), "marketing.welcome_reward");
            program.setWelcomeStamps(((Number) patch.get("welcomeStamps")).intValue());
        }
        if (patch.containsKey("status")) program.setStatus(ProgramStatus.valueOf(String.valueOf(patch.get("status"))));
        if (patch.containsKey("design")) {
            applyDesign(program, Json.read(Json.write(patch.get("design"))));
        }
        return program;
    }

    @Transactional(readOnly = true)
    public List<CustomerEntity> searchCustomers(String query) {
        UUID businessId = TenantContext.require().businessId();
        String exact = query == null ? "" : query.trim();
        String like = "%" + exact.toLowerCase(Locale.ROOT) + "%";
        return customers.search(businessId, like, exact).stream().limit(25).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> customerDetail(UUID id) {
        UUID businessId = TenantContext.require().businessId();
        CustomerEntity customer = customers.findByIdAndBusinessId(id, businessId).orElseThrow(() -> ApiException.notFound("Customer was not found."));
        return Map.of(
                "customer", customer,
                "cards", cards.findByBusinessIdAndCustomerId(businessId, id),
                "rewards", rewards.findByBusinessIdAndCustomerIdOrderByEarnedAtDesc(businessId, id),
                "transactions", cards.findByBusinessIdAndCustomerId(businessId, id).stream()
                        .flatMap(card -> transactions.findByCardIdOrderByCreatedAtDesc(card.getId()).stream()).limit(50).toList());
    }

    @Transactional
    public void anonymize(UUID id) {
        TenantContext.requireRole(MembershipRole.BUSINESS_OWNER, MembershipRole.BUSINESS_MANAGER);
        CustomerEntity customer = customers.findByIdAndBusinessId(id, TenantContext.require().businessId())
                .orElseThrow(() -> ApiException.notFound("Customer was not found."));
        customer.setAnonymized(true);
        customer.setFirstName(null);
        customer.setLastName(null);
        customer.setEmail(null);
        customer.setPhone(null);
        customer.setPublicCode(Tokens.publicCode());
        audit.record(customer.getBusinessId(), TenantContext.require().userId(), "CUSTOMER_ANONYMIZED", "customer", customer.getId().toString(), Map.of());
    }

    @Transactional(readOnly = true)
    public List<CampaignEntity> campaigns() {
        return campaigns.findByBusinessIdOrderByCreatedAtDesc(TenantContext.require().businessId());
    }

    @Transactional
    public CampaignEntity createCampaign(String type, String name, String ruleJson) {
        TenantContext.Tenant tenant = TenantContext.requireRole(MembershipRole.BUSINESS_OWNER, MembershipRole.BUSINESS_MANAGER);
        access.requireLoyalty(tenant.businessId());
        String feature = CAMPAIGN_FEATURES.get(type);
        if (feature == null) {
            throw ApiException.badRequest("CAMPAIGN_UNKNOWN", "Unknown campaign type.");
        }
        entitlements.requireFeature(tenant.businessId(), feature);
        if (!IMPLEMENTED_CAMPAIGNS.contains(type)) {
            throw ApiException.forbidden("FEATURE_UNAVAILABLE", "This campaign type is not available yet.");
        }
        CampaignEntity campaign = new CampaignEntity();
        campaign.setBusinessId(tenant.businessId());
        campaign.setCampaignType(CampaignType.valueOf(type));
        campaign.setName(name.trim());
        campaign.setStatus(CampaignStatus.DRAFT);
        campaign.setAudience(app.taza.domain.Enums.Audience.ALL_CUSTOMERS);
        campaign.setTimesApplied(0);
        campaigns.save(campaign);
        if (ruleJson != null && !ruleJson.isBlank()) {
            CampaignRuleEntity rule = new CampaignRuleEntity();
            rule.setCampaignId(campaign.getId());
            rule.setRuleKey("DOUBLE_STAMPS".equals(type) ? "multiplier" : "window");
            rule.setRuleValue(ruleJson);
            rules.save(rule);
        }
        return campaign;
    }

    @Transactional
    public CampaignEntity updateCampaignStatus(UUID id, String status) {
        TenantContext.requireRole(MembershipRole.BUSINESS_OWNER, MembershipRole.BUSINESS_MANAGER);
        access.requireLoyalty(TenantContext.require().businessId());
        CampaignEntity campaign = campaigns.findByIdAndBusinessId(id, TenantContext.require().businessId())
                .orElseThrow(() -> ApiException.notFound("Campaign was not found."));
        campaign.setStatus(CampaignStatus.valueOf(status));
        return campaign;
    }

    @Transactional(readOnly = true)
    public List<app.taza.domain.NotificationEntity> notifications(UUID userId) {
        return notifications.findTop50ByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public void markRead(UUID userId, UUID id) {
        notifications.findByIdAndUserId(id, userId).ifPresent(notification -> notification.setReadAt(java.time.Instant.now()));
    }

    @Transactional
    public SupportCaseEntity openCase(String subject, String body) {
        TenantContext.Tenant tenant = TenantContext.require();
        SupportCaseEntity supportCase = new SupportCaseEntity();
        supportCase.setBusinessId(tenant.businessId());
        supportCase.setOpenedByUserId(tenant.userId());
        supportCase.setSubject(subject.trim());
        supportCase.setBody(body.trim());
        supportCase.setStatus(SupportStatus.OPEN);
        supportCase.setPriority(entitlements.decide(tenant.businessId(), "support.priority").allowed() ? SupportPriority.PRIORITY : SupportPriority.STANDARD);
        return supportCases.save(supportCase);
    }

    @Transactional
    public StoredAssetEntity storeAsset(MultipartFile file) throws IOException {
        TenantContext.Tenant tenant = TenantContext.requireRole(MembershipRole.BUSINESS_OWNER, MembershipRole.BUSINESS_MANAGER);
        entitlements.requireFeature(tenant.businessId(), "branding.custom_logo");
        if (file.getSize() > 2_000_000) {
            throw ApiException.badRequest("FILE_TOO_LARGE", "Images must be 2 MB or smaller.");
        }
        String type = file.getContentType() == null ? "" : file.getContentType();
        if (!type.equals("image/png") && !type.equals("image/jpeg")) {
            throw ApiException.badRequest("FILE_TYPE", "Upload a PNG or JPEG image.");
        }
        BufferedImage image = ImageIO.read(file.getInputStream());
        if (image == null || image.getWidth() < 64 || image.getHeight() < 64 || image.getWidth() > 4096 || image.getHeight() > 4096) {
            throw ApiException.badRequest("FILE_DIMENSIONS", "Images must be between 64 and 4096 pixels on each side.");
        }
        UUID id = UUID.randomUUID();
        String extension = type.equals("image/png") ? "png" : "jpg";
        Path directory = Path.of(storageDirectory, tenant.businessId().toString());
        Files.createDirectories(directory);
        Path target = directory.resolve(id + "." + extension);
        Files.write(target, file.getBytes());
        StoredAssetEntity asset = new StoredAssetEntity();
        asset.setId(id);
        asset.setBusinessId(tenant.businessId());
        asset.setOriginalName(file.getOriginalFilename() == null ? "image." + extension : file.getOriginalFilename());
        asset.setContentType(type);
        asset.setByteSize(file.getSize());
        asset.setWidth(image.getWidth());
        asset.setHeight(image.getHeight());
        asset.setStoragePath(target.toString());
        return assets.save(asset);
    }

    @Transactional(readOnly = true)
    public StoredAssetEntity asset(UUID id) {
        return assets.findById(id).orElseThrow(() -> ApiException.notFound("Image was not found."));
    }

    public String assetUrl(UUID id) {
        return publicBaseUrl + "/" + id;
    }

    private void applyDesign(LoyaltyProgramEntity program, JsonNode incoming) {
        JsonNode current = Json.read(program.getDesignJson());
        UUID businessId = program.getBusinessId();
        requireSameOrEntitled(businessId, "branding.custom_colors", current, incoming, "backgroundColor", "foregroundColor", "labelColor");
        requireSameOrEntitled(businessId, "branding.custom_logo", current, incoming, "logoAssetId", "stripAssetId");
        requireSameOrEntitled(businessId, "branding.custom_stamp_icons", current, incoming, "stampIcon");
        if (incoming.path("showTazaBranding").asBoolean(true) != current.path("showTazaBranding").asBoolean(true)) {
            entitlements.requireFeature(businessId, "branding.white_label");
        }
        program.setDesignJson(Json.write(incoming));
    }

    private void requireSameOrEntitled(UUID businessId, String feature, JsonNode current, JsonNode incoming, String... fields) {
        for (String field : fields) {
            if (!incoming.path(field).toString().equals(current.path(field).toString())) {
                entitlements.requireFeature(businessId, feature);
                return;
            }
        }
    }

    private String uniqueSlug(String base) {
        String slug = base;
        int suffix = 2;
        while (programs.existsByPublicSlug(slug)) {
            slug = base + "-" + suffix++;
        }
        return slug;
    }
}
