package app.taza.enrollment;

import app.taza.billing.EntitlementService;
import app.taza.billing.SubscriptionAccessService;
import app.taza.common.ApiException;
import app.taza.common.Json;
import app.taza.common.Tokens;
import app.taza.domain.BusinessEntity;
import app.taza.domain.CustomerEntity;
import app.taza.domain.Enums.CardStatus;
import app.taza.domain.Enums.ConsentPurpose;
import app.taza.domain.Enums.ProgramStatus;
import app.taza.domain.LoyaltyCardEntity;
import app.taza.domain.LoyaltyProgramEntity;
import app.taza.domain.MarketingConsentEntity;
import app.taza.loyalty.StampEngine;
import app.taza.repo.BusinessRepository;
import app.taza.repo.CustomerRepository;
import app.taza.repo.LoyaltyCardRepository;
import app.taza.repo.LoyaltyProgramRepository;
import app.taza.repo.MarketingConsentRepository;
import app.taza.security.JwtService;
import app.taza.wallet.WalletService;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Service
public class EnrollmentService {

    private final LoyaltyProgramRepository programs;
    private final BusinessRepository businesses;
    private final CustomerRepository customers;
    private final LoyaltyCardRepository cards;
    private final MarketingConsentRepository consents;
    private final SubscriptionAccessService access;
    private final EntitlementService entitlements;
    private final StampEngine stamps;
    private final WalletService wallets;
    private final JwtService jwtService;
    private final Clock clock;

    public EnrollmentService(
            LoyaltyProgramRepository programs,
            BusinessRepository businesses,
            CustomerRepository customers,
            LoyaltyCardRepository cards,
            MarketingConsentRepository consents,
            SubscriptionAccessService access,
            EntitlementService entitlements,
            StampEngine stamps,
            WalletService wallets,
            JwtService jwtService,
            Clock clock) {
        this.programs = programs;
        this.businesses = businesses;
        this.customers = customers;
        this.cards = cards;
        this.consents = consents;
        this.access = access;
        this.entitlements = entitlements;
        this.stamps = stamps;
        this.wallets = wallets;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PublicProgram publicProgram(String slug) {
        LoyaltyProgramEntity program = programs.findByPublicSlug(slug).filter(item -> item.getStatus() == ProgramStatus.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("This enrollment page is not available."));
        BusinessEntity business = businesses.findById(program.getBusinessId()).orElseThrow();
        boolean open = access.evaluate(business.getId()).loyaltyOperationsAllowed();
        return toPublic(business, program, open);
    }

    @Transactional
    public EnrollResult enroll(String slug, String firstName, String email, String phone, boolean marketingConsent) {
        LoyaltyProgramEntity program = programs.findByPublicSlug(slug).filter(item -> item.getStatus() == ProgramStatus.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("This enrollment page is not available."));
        access.requireLoyalty(program.getBusinessId());
        CustomerEntity customer = null;
        if (email != null && !email.isBlank()) {
            customer = customers.findByBusinessIdAndEmailIgnoreCase(program.getBusinessId(), email.trim().toLowerCase())
                    .filter(found -> !found.isAnonymized())
                    .orElse(null);
        }
        boolean created = customer == null;
        if (created) {
            customer = new CustomerEntity();
            customer.setBusinessId(program.getBusinessId());
            customer.setPublicCode(Tokens.publicCode());
            customer.setEnrolledAt(clock.instant());
            customer.setAnonymized(false);
        }
        if (firstName != null && !firstName.isBlank()) {
            customer.setFirstName(firstName.trim());
        }
        if (email != null && !email.isBlank()) {
            customer.setEmail(email.trim().toLowerCase());
        }
        if (phone != null && !phone.isBlank()) {
            customer.setPhone(phone.trim());
        }
        customers.save(customer);
        recordConsent(customer, marketingConsent);
        LoyaltyCardEntity card = cards.findByCustomerIdAndProgramId(customer.getId(), program.getId()).orElse(null);
        boolean newCard = card == null;
        if (newCard) {
            card = new LoyaltyCardEntity();
            card.setBusinessId(program.getBusinessId());
            card.setCustomerId(customer.getId());
            card.setProgramId(program.getId());
            card.setStampBalance(0);
            card.setLifetimeStamps(0);
            card.setStatus(CardStatus.ACTIVE);
            cards.save(card);
            stamps.grantWelcome(card, program);
        }
        wallets.ensurePasses(card);
        BusinessEntity business = businesses.findById(program.getBusinessId()).orElseThrow();
        return new EnrollResult(jwtService.customerToken(customer.getId(), program.getBusinessId()), customer.getPublicCode(), newCard, toPublic(business, program, true), wallets.status(card));
    }

    private void recordConsent(CustomerEntity customer, boolean granted) {
        MarketingConsentEntity consent = consents.findByCustomerIdAndPurpose(customer.getId(), ConsentPurpose.MARKETING_EMAIL)
                .orElseGet(MarketingConsentEntity::new);
        consent.setBusinessId(customer.getBusinessId());
        consent.setCustomerId(customer.getId());
        consent.setPurpose(ConsentPurpose.MARKETING_EMAIL);
        consent.setGranted(granted);
        consent.setConsentVersion("2026-12-07");
        consent.setSource("ENROLLMENT");
        consent.setRecordedAt(clock.instant());
        consents.save(consent);
    }

    private PublicProgram toPublic(BusinessEntity business, LoyaltyProgramEntity program, boolean accepting) {
        JsonNode design = Json.read(program.getDesignJson());
        boolean whiteLabel = entitlements.decide(business.getId(), "branding.white_label").allowed() && !design.path("showTazaBranding").asBoolean(true);
        boolean colors = entitlements.decide(business.getId(), "branding.custom_colors").allowed();
        return new PublicProgram(
                program.getPublicSlug(),
                business.getName(),
                business.getLogoUrl(),
                program.getName(),
                program.getRewardName(),
                program.getRewardDescription(),
                program.getDescription(),
                program.getTerms(),
                program.getStampsRequired(),
                program.getMinPurchaseAmountMinor(),
                program.getCurrency(),
                program.getMaxStampsPerDay(),
                colors ? design.path("backgroundColor").asString("#183D35") : "#183D35",
                colors ? design.path("foregroundColor").asString("#FFFFFF") : "#FFFFFF",
                !whiteLabel,
                accepting);
    }

    public record PublicProgram(
            String slug,
            String businessName,
            String logoUrl,
            String programName,
            String rewardName,
            String rewardDescription,
            String description,
            String terms,
            int stampsRequired,
            long minPurchaseAmountMinor,
            String currency,
            Integer maxStampsPerDay,
            String backgroundColor,
            String foregroundColor,
            boolean showTazaBranding,
            boolean acceptingEnrollments) {}

    public record EnrollResult(String portalToken, String publicCode, boolean newCard, PublicProgram program, WalletService.WalletStatus wallet) {}
}
