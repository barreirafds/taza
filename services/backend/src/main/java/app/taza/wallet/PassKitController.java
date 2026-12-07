package app.taza.wallet;

import app.taza.common.ApiException;
import app.taza.config.TazaProperties;
import app.taza.domain.WalletPassEntity;
import app.taza.repo.LoyaltyCardRepository;
import app.taza.repo.WalletDeviceRegistrationRepository;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PassKitController {

    private final WalletService wallets;
    private final TazaProperties properties;
    private final LoyaltyCardRepository cards;
    private final WalletDeviceRegistrationRepository devices;

    public PassKitController(WalletService wallets, TazaProperties properties, LoyaltyCardRepository cards, WalletDeviceRegistrationRepository devices) {
        this.wallets = wallets;
        this.properties = properties;
        this.cards = cards;
        this.devices = devices;
    }

    @PostMapping("/wallet/apple/v1/devices/{deviceLibraryIdentifier}/registrations/{passTypeIdentifier}/{serialNumber}")
    public ResponseEntity<Void> register(
            @PathVariable String deviceLibraryIdentifier,
            @PathVariable String passTypeIdentifier,
            @PathVariable String serialNumber,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody Map<String, String> body) {
        wallets.registerDevice(deviceLibraryIdentifier, passTypeIdentifier, serialNumber, body.get("pushToken"), authorization);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @DeleteMapping("/wallet/apple/v1/devices/{deviceLibraryIdentifier}/registrations/{passTypeIdentifier}/{serialNumber}")
    public ResponseEntity<Void> unregister(
            @PathVariable String deviceLibraryIdentifier,
            @PathVariable String serialNumber,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        wallets.unregisterDevice(deviceLibraryIdentifier, serialNumber, authorization);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/wallet/apple/v1/devices/{deviceLibraryIdentifier}/registrations/{passTypeIdentifier}")
    public Map<String, Object> serials(@PathVariable String deviceLibraryIdentifier, @RequestParam(required = false) String passesUpdatedSince) {
        return Map.of("lastUpdated", String.valueOf(System.currentTimeMillis() / 1000), "serialNumbers", wallets.serialsForDevice(deviceLibraryIdentifier));
    }

    @GetMapping("/wallet/apple/v1/passes/{passTypeIdentifier}/{serialNumber}")
    public ResponseEntity<byte[]> pass(
            @PathVariable String serialNumber,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        WalletPassEntity pass = wallets.requireApplePass(serialNumber, authorization);
        if (!properties.apple().credentialsPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "WALLET_NOT_CONFIGURED", "Apple Wallet certificates are not configured. A signed pass was not created.");
        }
        byte[] body = wallets.applePass(pass.getCardId(), pass.getBusinessId());
        return ResponseEntity.ok().header("Content-Type", "application/vnd.apple.pkpass").body(body);
    }

    @PostMapping("/wallet/apple/v1/log")
    public ResponseEntity<Void> log(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok().build();
    }
}
