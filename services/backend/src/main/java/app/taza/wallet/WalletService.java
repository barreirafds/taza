package app.taza.wallet;

import app.taza.billing.EntitlementService;
import app.taza.common.ApiException;
import app.taza.common.Json;
import app.taza.common.Tokens;
import app.taza.config.TazaProperties;
import app.taza.domain.BusinessEntity;
import app.taza.domain.CustomerEntity;
import app.taza.domain.Enums.WalletProviderType;
import app.taza.domain.Enums.WalletSyncStatus;
import app.taza.domain.LoyaltyCardEntity;
import app.taza.domain.LoyaltyProgramEntity;
import app.taza.domain.WalletDeviceRegistrationEntity;
import app.taza.domain.WalletPassEntity;
import app.taza.domain.WalletSyncLogEntity;
import app.taza.repo.BusinessRepository;
import app.taza.repo.CustomerRepository;
import app.taza.repo.LoyaltyCardRepository;
import app.taza.repo.LoyaltyProgramRepository;
import app.taza.repo.WalletDeviceRegistrationRepository;
import app.taza.repo.WalletPassRepository;
import app.taza.repo.WalletSyncLogRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WalletService {

    private final TazaProperties properties;
    private final EntitlementService entitlements;
    private final WalletPassRepository passes;
    private final WalletDeviceRegistrationRepository devices;
    private final WalletSyncLogRepository logs;
    private final LoyaltyCardRepository cards;
    private final LoyaltyProgramRepository programs;
    private final CustomerRepository customers;
    private final BusinessRepository businesses;
    private final ApplePassBuilder apple;
    private final GoogleWalletClient google;
    private final Clock clock;

    public WalletService(
            TazaProperties properties,
            EntitlementService entitlements,
            WalletPassRepository passes,
            WalletDeviceRegistrationRepository devices,
            WalletSyncLogRepository logs,
            LoyaltyCardRepository cards,
            LoyaltyProgramRepository programs,
            CustomerRepository customers,
            BusinessRepository businesses,
            ApplePassBuilder apple,
            GoogleWalletClient google,
            Clock clock) {
        this.properties = properties;
        this.entitlements = entitlements;
        this.passes = passes;
        this.devices = devices;
        this.logs = logs;
        this.cards = cards;
        this.programs = programs;
        this.customers = customers;
        this.businesses = businesses;
        this.apple = apple;
        this.google = google;
        this.clock = clock;
    }

    @Transactional
    public void ensurePasses(LoyaltyCardEntity card) {
        ensure(card, WalletProviderType.APPLE);
        ensure(card, WalletProviderType.GOOGLE);
    }

    @Transactional(readOnly = true)
    public WalletStatus status(LoyaltyCardEntity card) {
        WalletPassEntity applePass = passes.findByCardIdAndProvider(card.getId(), WalletProviderType.APPLE).orElse(null);
        WalletPassEntity googlePass = passes.findByCardIdAndProvider(card.getId(), WalletProviderType.GOOGLE).orElse(null);
        boolean appleReady = properties.apple().credentialsPresent() && entitlements.decide(card.getBusinessId(), "wallet.apple").allowed();
        boolean googleReady = properties.google().credentialsPresent() && entitlements.decide(card.getBusinessId(), "wallet.google").allowed();
        return new WalletStatus(
                providerState("apple", appleReady, applePass),
                providerState("google", googleReady, googlePass));
    }

    @Transactional
    public byte[] applePass(UUID cardId, UUID businessId) {
        if (!properties.apple().credentialsPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "WALLET_NOT_CONFIGURED", "Apple Wallet certificates are not configured. A signed pass was not created.");
        }
        entitlements.requireFeature(businessId, "wallet.apple");
        LoyaltyCardEntity card = cards.findByIdAndBusinessId(cardId, businessId).orElseThrow(() -> ApiException.notFound("Card was not found."));
        WalletPassEntity pass = passes.findByCardIdAndProvider(cardId, WalletProviderType.APPLE).orElseThrow();
        return buildApple(card, pass);
    }

    @Transactional
    public GoogleLink googleLink(UUID cardId, UUID businessId) {
        if (!properties.google().credentialsPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "WALLET_NOT_CONFIGURED", "Google Wallet issuer credentials are not configured. An Add to Google Wallet link was not created.");
        }
        entitlements.requireFeature(businessId, "wallet.google");
        LoyaltyCardEntity card = cards.findByIdAndBusinessId(cardId, businessId).orElseThrow();
        WalletPassEntity pass = passes.findByCardIdAndProvider(cardId, WalletProviderType.GOOGLE).orElseThrow();
        String url = google.saveLink(snapshot(card, pass));
        pass.setSyncStatus(WalletSyncStatus.SYNCED);
        pass.setLastSyncedAt(clock.instant());
        log(card.getBusinessId(), pass, "SYNCED", "Save link created.");
        return new GoogleLink(url, "google");
    }

    @Transactional
    public void syncCard(UUID cardId) {
        LoyaltyCardEntity card = cards.findById(cardId).orElse(null);
        if (card == null) {
            return;
        }
        if (overMonthlyLimit(card.getBusinessId())) {
            passes.findByBusinessId(card.getBusinessId()).forEach(pass -> {
                if (pass.getCardId().equals(cardId)) {
                    pass.setSyncStatus(WalletSyncStatus.DEFERRED);
                    pass.setLastError("Monthly wallet update safeguard reached. The stamp was kept.");
                    log(card.getBusinessId(), pass, "DEFERRED", pass.getLastError());
                }
            });
            return;
        }
        for (WalletProviderType provider : List.of(WalletProviderType.APPLE, WalletProviderType.GOOGLE)) {
            WalletPassEntity pass = passes.findByCardIdAndProvider(cardId, provider).orElse(null);
            if (pass == null) {
                continue;
            }
            pass.setUpdatedTag(String.valueOf(clock.instant().getEpochSecond()));
            try {
                if (provider == WalletProviderType.APPLE && properties.apple().credentialsPresent()) {
                    apple.notifyDevices(properties.apple(), devices.findByWalletPassId(pass.getId()));
                    pass.setSyncStatus(WalletSyncStatus.SYNCED);
                    log(card.getBusinessId(), pass, "SYNCED", "Apple pass update queued.");
                } else if (provider == WalletProviderType.GOOGLE && properties.google().credentialsPresent()) {
                    google.patchObject(snapshot(card, pass));
                    pass.setSyncStatus(WalletSyncStatus.SYNCED);
                    log(card.getBusinessId(), pass, "SYNCED", "Google Wallet object updated.");
                } else {
                    pass.setSyncStatus(WalletSyncStatus.MOCK);
                    pass.setLastError("Provider credentials are not configured.");
                    log(card.getBusinessId(), pass, "MOCK", "Wallet provider is not configured. The loyalty transaction was not changed.");
                }
                pass.setLastSyncedAt(clock.instant());
            } catch (RuntimeException exception) {
                pass.setSyncStatus(WalletSyncStatus.FAILED);
                pass.setLastError(trim(exception.getMessage()));
                log(card.getBusinessId(), pass, "FAILED", pass.getLastError());
            }
        }
    }

    @Transactional
    public void registerDevice(String deviceLibraryIdentifier, String passTypeIdentifier, String serial, String pushToken, String authorization) {
        WalletPassEntity pass = authorizedPass(serial, authorization);
        if (!passTypeIdentifier.equals(properties.apple().passTypeId())) {
            throw ApiException.notFound("Pass type was not found.");
        }
        WalletDeviceRegistrationEntity registration = devices.findByWalletPassIdAndDeviceLibraryIdentifier(pass.getId(), deviceLibraryIdentifier)
                .orElseGet(WalletDeviceRegistrationEntity::new);
        registration.setWalletPassId(pass.getId());
        registration.setDeviceLibraryIdentifier(deviceLibraryIdentifier);
        registration.setPushToken(pushToken);
        devices.save(registration);
    }

    @Transactional
    public void unregisterDevice(String deviceLibraryIdentifier, String serial, String authorization) {
        WalletPassEntity pass = authorizedPass(serial, authorization);
        devices.findByWalletPassIdAndDeviceLibraryIdentifier(pass.getId(), deviceLibraryIdentifier).ifPresent(devices::delete);
    }

    @Transactional(readOnly = true)
    public Optional<WalletPassEntity> findSerial(String serial) {
        return passes.findBySerialNumber(serial);
    }

    @Transactional(readOnly = true)
    public WalletPassEntity requireApplePass(String serial, String authorization) {
        return authorizedPass(serial, authorization);
    }

    @Transactional(readOnly = true)
    public List<String> serialsForDevice(String deviceLibraryIdentifier) {
        return devices.findByDeviceLibraryIdentifier(deviceLibraryIdentifier).stream()
                .map(registration -> passes.findById(registration.getWalletPassId()).map(WalletPassEntity::getSerialNumber).orElse(null))
                .filter(serial -> serial != null)
                .toList();
    }

    private WalletPassEntity authorizedPass(String serial, String authorization) {
        WalletPassEntity pass = passes.findBySerialNumber(serial).orElseThrow(() -> ApiException.notFound("Pass was not found."));
        String expected = "ApplePass " + pass.getAuthenticationToken();
        if (authorization == null || !authorization.equals(expected)) {
            throw ApiException.unauthorized("Pass authentication failed.");
        }
        return pass;
    }

    private byte[] buildApple(LoyaltyCardEntity card, WalletPassEntity pass) {
        return apple.signedPackage(snapshot(card, pass));
    }

    private PassSnapshot snapshot(LoyaltyCardEntity card, WalletPassEntity pass) {
        LoyaltyProgramEntity program = programs.findById(card.getProgramId()).orElseThrow();
        CustomerEntity customer = customers.findById(card.getCustomerId()).orElseThrow();
        BusinessEntity business = businesses.findById(card.getBusinessId()).orElseThrow();
        return new PassSnapshot(pass, card, program, customer, business, properties);
    }

    private void ensure(LoyaltyCardEntity card, WalletProviderType provider) {
        if (passes.findByCardIdAndProvider(card.getId(), provider).isPresent()) {
            return;
        }
        WalletPassEntity pass = new WalletPassEntity();
        pass.setBusinessId(card.getBusinessId());
        pass.setCardId(card.getId());
        pass.setProvider(provider);
        pass.setSerialNumber(UUID.randomUUID().toString());
        pass.setAuthenticationToken(Tokens.randomUrlToken());
        pass.setSyncStatus(provider == WalletProviderType.APPLE && properties.apple().credentialsPresent()
                || provider == WalletProviderType.GOOGLE && properties.google().credentialsPresent()
                ? WalletSyncStatus.PENDING : WalletSyncStatus.MOCK);
        pass.setUpdatedTag(String.valueOf(clock.instant().getEpochSecond()));
        passes.save(pass);
    }

    private boolean overMonthlyLimit(UUID businessId) {
        Instant start = YearMonth.now(ZoneOffset.UTC).atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        return logs.countByBusinessIdAndCreatedAtGreaterThanEqual(businessId, start) >= entitlements.limit(businessId, "wallet.updates_per_month");
    }

    private void log(UUID businessId, WalletPassEntity pass, String outcome, String message) {
        WalletSyncLogEntity row = new WalletSyncLogEntity();
        row.setBusinessId(businessId);
        row.setWalletPassId(pass.getId());
        row.setProvider(pass.getProvider());
        row.setOutcome(outcome);
        row.setMessage(trim(message));
        logs.save(row);
    }

    private ProviderState providerState(String name, boolean ready, WalletPassEntity pass) {
        if (!ready) {
            return new ProviderState(name, "mock", false, null, "Credentials are not configured. No wallet pass was issued.");
        }
        return new ProviderState(name, name, true, pass == null ? null : pass.getSerialNumber(), pass == null ? null : pass.getSyncStatus().name());
    }

    private static String trim(String message) {
        if (message == null) {
            return null;
        }
        return message.length() > 380 ? message.substring(0, 380) : message;
    }

    public record WalletStatus(ProviderState apple, ProviderState google) {}
    public record ProviderState(String provider, String mode, boolean available, String serialNumber, String detail) {}
    public record GoogleLink(String url, String provider) {}
    public record PassSnapshot(WalletPassEntity pass, LoyaltyCardEntity card, LoyaltyProgramEntity program, CustomerEntity customer, BusinessEntity business, TazaProperties properties) {
        public String designColor(String field, String fallback) {
            return Json.read(program.getDesignJson()).path(field).asString(fallback);
        }
    }
}
