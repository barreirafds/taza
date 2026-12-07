package app.taza.enrollment;

import app.taza.common.ApiException;
import app.taza.common.Json;
import app.taza.domain.CustomerEntity;
import app.taza.domain.Enums.CardStatus;
import app.taza.domain.Enums.ConsentPurpose;
import app.taza.domain.LoyaltyCardEntity;
import app.taza.domain.LoyaltyTransactionEntity;
import app.taza.domain.MarketingConsentEntity;
import app.taza.domain.RewardEntity;
import app.taza.repo.CustomerRepository;
import app.taza.repo.LoyaltyCardRepository;
import app.taza.repo.LoyaltyTransactionRepository;
import app.taza.repo.MarketingConsentRepository;
import app.taza.repo.RewardRepository;
import app.taza.tenant.TenantContext;
import app.taza.wallet.WalletService;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PortalController {

    private final CustomerRepository customers;
    private final LoyaltyCardRepository cards;
    private final LoyaltyTransactionRepository transactions;
    private final RewardRepository rewards;
    private final MarketingConsentRepository consents;
    private final WalletService wallets;
    private final Clock clock;

    public PortalController(
            CustomerRepository customers,
            LoyaltyCardRepository cards,
            LoyaltyTransactionRepository transactions,
            RewardRepository rewards,
            MarketingConsentRepository consents,
            WalletService wallets,
            Clock clock) {
        this.customers = customers;
        this.cards = cards;
        this.transactions = transactions;
        this.rewards = rewards;
        this.consents = consents;
        this.wallets = wallets;
        this.clock = clock;
    }

    @GetMapping("/api/v1/portal/card")
    public Map<String, Object> card() {
        TenantContext.Tenant tenant = TenantContext.require();
        CustomerEntity customer = customer(tenant);
        List<LoyaltyCardEntity> owned = cards.findByBusinessIdAndCustomerId(tenant.businessId(), customer.getId());
        LoyaltyCardEntity card = owned.stream().findFirst().orElseThrow(() -> ApiException.notFound("No card is enrolled."));
        List<RewardEntity> available = rewards.findByCardIdAndStatusOrderByEarnedAtAsc(card.getId(), app.taza.domain.Enums.RewardStatus.AVAILABLE);
        return Map.of(
                "customer", Map.of("firstName", customer.getFirstName() == null ? "" : customer.getFirstName(), "publicCode", customer.getPublicCode()),
                "card", Map.of("id", card.getId(), "stampBalance", card.getStampBalance(), "lifetimeStamps", card.getLifetimeStamps(), "programId", card.getProgramId()),
                "rewards", available.stream().map(reward -> Map.of("id", reward.getId(), "name", reward.getRewardName(), "expiresAt", reward.getExpiresAt() == null ? "" : reward.getExpiresAt().toString())).toList(),
                "wallet", wallets.status(card));
    }

    @GetMapping("/api/v1/portal/transactions")
    public List<LoyaltyControllerView> transactions() {
        TenantContext.Tenant tenant = TenantContext.require();
        CustomerEntity customer = customer(tenant);
        return cards.findByBusinessIdAndCustomerId(tenant.businessId(), customer.getId()).stream()
                .flatMap(card -> transactions.findByCardIdOrderByCreatedAtDesc(card.getId()).stream())
                .map(row -> new LoyaltyControllerView(row.getTransactionType().name(), row.getStampsDelta(), row.getStampBalanceAfter(), row.getCreatedAt().toString(), row.getNote()))
                .toList();
    }

    @PostMapping("/api/v1/portal/consent")
    public Map<String, Boolean> consent(@RequestBody ConsentRequest request) {
        TenantContext.Tenant tenant = TenantContext.require();
        CustomerEntity customer = customer(tenant);
        MarketingConsentEntity consent = consents.findByCustomerIdAndPurpose(customer.getId(), ConsentPurpose.MARKETING_EMAIL).orElseGet(MarketingConsentEntity::new);
        consent.setBusinessId(customer.getBusinessId());
        consent.setCustomerId(customer.getId());
        consent.setPurpose(ConsentPurpose.MARKETING_EMAIL);
        consent.setGranted(request.granted());
        consent.setConsentVersion("2026-12-07");
        consent.setSource("PORTAL");
        consent.setRecordedAt(clock.instant());
        consents.save(consent);
        return Map.of("granted", request.granted());
    }

    @DeleteMapping("/api/v1/portal/account")
    public Map<String, String> delete() {
        anonymize(customer(TenantContext.require()));
        return Map.of("status", "anonymized");
    }

    @GetMapping("/api/v1/portal/export")
    public Map<String, Object> export() {
        CustomerEntity customer = customer(TenantContext.require());
        return Map.of("customer", Json.write(Map.of(
                "firstName", customer.getFirstName() == null ? "" : customer.getFirstName(),
                "email", customer.getEmail() == null ? "" : customer.getEmail(),
                "publicCode", customer.getPublicCode())));
    }

    @GetMapping("/api/v1/portal/wallet/apple")
    public ResponseEntity<byte[]> apple() {
        LoyaltyCardEntity card = primaryCard();
        byte[] body = wallets.applePass(card.getId(), card.getBusinessId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=taza.pkpass")
                .contentType(MediaType.parseMediaType("application/vnd.apple.pkpass"))
                .body(body);
    }

    @GetMapping("/api/v1/portal/wallet/google")
    public WalletService.GoogleLink google() {
        LoyaltyCardEntity card = primaryCard();
        return wallets.googleLink(card.getId(), card.getBusinessId());
    }

    private LoyaltyCardEntity primaryCard() {
        TenantContext.Tenant tenant = TenantContext.require();
        return cards.findByBusinessIdAndCustomerId(tenant.businessId(), tenant.customerId()).stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("No card is enrolled."));
    }

    private CustomerEntity customer(TenantContext.Tenant tenant) {
        return customers.findByIdAndBusinessId(tenant.customerId(), tenant.businessId())
                .filter(found -> !found.isAnonymized())
                .orElseThrow(() -> ApiException.notFound("Customer account was not found."));
    }

    private void anonymize(CustomerEntity customer) {
        customer.setFirstName(null);
        customer.setLastName(null);
        customer.setEmail(null);
        customer.setPhone(null);
        customer.setAnonymized(true);
        customer.setPublicCode(app.taza.common.Tokens.publicCode());
        cards.findByBusinessIdAndCustomerId(customer.getBusinessId(), customer.getId()).forEach(card -> card.setStatus(CardStatus.BLOCKED));
    }

    public record ConsentRequest(boolean granted) {}
    public record LoyaltyControllerView(String type, int stampsDelta, int balanceAfter, String createdAt, String note) {}
}
