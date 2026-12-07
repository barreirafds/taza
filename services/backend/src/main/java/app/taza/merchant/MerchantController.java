package app.taza.merchant;

import app.taza.domain.BusinessEntity;
import app.taza.domain.BusinessLocationEntity;
import app.taza.domain.CampaignEntity;
import app.taza.domain.CustomerEntity;
import app.taza.domain.LoyaltyProgramEntity;
import app.taza.domain.StoredAssetEntity;
import app.taza.domain.SupportCaseEntity;
import app.taza.security.AuthPrincipal;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class MerchantController {

    private final MerchantService merchant;

    public MerchantController(MerchantService merchant) {
        this.merchant = merchant;
    }

    @GetMapping("/api/v1/business")
    public BusinessEntity business() { return merchant.business(); }

    @PatchMapping("/api/v1/business")
    public BusinessEntity updateBusiness(@RequestBody BusinessPatch patch) {
        return merchant.updateBusiness(patch.name(), patch.supportEmail(), patch.brandColor());
    }

    @GetMapping("/api/v1/locations")
    public List<BusinessLocationEntity> locations() { return merchant.locations(); }

    @PostMapping("/api/v1/locations")
    @ResponseStatus(HttpStatus.CREATED)
    public BusinessLocationEntity createLocation(@RequestBody LocationRequest request) {
        return merchant.createLocation(request.name(), request.address(), request.city());
    }

    @PostMapping("/api/v1/locations/{id}/disable")
    public BusinessLocationEntity disableLocation(@PathVariable UUID id) { return merchant.disableLocation(id); }

    @GetMapping("/api/v1/employees")
    public List<Map<String, Object>> employees() { return merchant.employees(); }

    @PostMapping("/api/v1/employees")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> addEmployee(@RequestBody EmployeeRequest request) {
        return merchant.addEmployee(request.fullName(), request.email(), request.password(), request.role(), request.permissions());
    }

    @PostMapping("/api/v1/employees/{id}/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disableEmployee(@PathVariable UUID id) { merchant.disableEmployee(id); }

    @GetMapping("/api/v1/programs")
    public List<LoyaltyProgramEntity> programs() { return merchant.programs(); }

    @PostMapping("/api/v1/programs")
    @ResponseStatus(HttpStatus.CREATED)
    public LoyaltyProgramEntity createProgram(@RequestBody ProgramRequest request) {
        return merchant.createProgram(request.name(), request.rewardName(), request.stampsRequired(), request.minPurchaseAmountMinor(), request.maxStampsPerDay(), request.resetBehavior());
    }

    @PatchMapping("/api/v1/programs/{id}")
    public LoyaltyProgramEntity updateProgram(@PathVariable UUID id, @RequestBody Map<String, Object> patch) {
        return merchant.updateProgram(id, patch);
    }

    @GetMapping("/api/v1/customers")
    public List<CustomerEntity> customers(@RequestParam(name = "query", defaultValue = "") String query) {
        return merchant.searchCustomers(query);
    }

    @GetMapping("/api/v1/customers/{id}")
    public Map<String, Object> customer(@PathVariable UUID id) { return merchant.customerDetail(id); }

    @PostMapping("/api/v1/customers/{id}/anonymize")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void anonymize(@PathVariable UUID id) { merchant.anonymize(id); }

    @GetMapping("/api/v1/campaigns")
    public List<CampaignEntity> campaigns() { return merchant.campaigns(); }

    @PostMapping("/api/v1/campaigns")
    @ResponseStatus(HttpStatus.CREATED)
    public CampaignEntity createCampaign(@RequestBody CampaignRequest request) {
        return merchant.createCampaign(request.type(), request.name(), request.ruleJson());
    }

    @PatchMapping("/api/v1/campaigns/{id}")
    public CampaignEntity updateCampaign(@PathVariable UUID id, @RequestBody Map<String, String> patch) {
        return merchant.updateCampaignStatus(id, patch.get("status"));
    }

    @GetMapping("/api/v1/notifications")
    public List<app.taza.domain.NotificationEntity> notifications(@AuthenticationPrincipal AuthPrincipal principal) {
        return merchant.notifications(principal.userId());
    }

    @PostMapping("/api/v1/notifications/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        merchant.markRead(principal.userId(), id);
    }

    @PostMapping("/api/v1/support/cases")
    @ResponseStatus(HttpStatus.CREATED)
    public SupportCaseEntity support(@RequestBody SupportRequest request) {
        return merchant.openCase(request.subject(), request.body());
    }

    @PostMapping(value = "/api/v1/assets", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> upload(@RequestParam("file") MultipartFile file) throws IOException {
        StoredAssetEntity asset = merchant.storeAsset(file);
        return Map.of("id", asset.getId(), "url", merchant.assetUrl(asset.getId()), "width", asset.getWidth(), "height", asset.getHeight());
    }

    @GetMapping("/api/v1/assets/{id}")
    public ResponseEntity<ByteArrayResource> download(@PathVariable UUID id) throws IOException {
        StoredAssetEntity asset = merchant.asset(id);
        byte[] bytes = Files.readAllBytes(java.nio.file.Path.of(asset.getStoragePath()));
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(asset.getContentType())).body(new ByteArrayResource(bytes));
    }

    @GetMapping("/api/v1/health")
    public Map<String, String> health() { return Map.of("status", "ok"); }

    public record BusinessPatch(String name, String supportEmail, String brandColor) {}
    public record LocationRequest(@NotBlank String name, String address, String city) {}
    public record EmployeeRequest(@NotBlank String fullName, @NotBlank String email, @NotBlank String password, @NotBlank String role, Map<String, Boolean> permissions) {}
    public record ProgramRequest(@NotBlank String name, @NotBlank String rewardName, @Min(1) int stampsRequired, @Min(0) long minPurchaseAmountMinor, Integer maxStampsPerDay, String resetBehavior) {}
    public record CampaignRequest(@NotBlank String type, @NotBlank String name, String ruleJson) {}
    public record SupportRequest(@NotBlank String subject, @NotBlank String body) {}
}
