package app.taza;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.taza.domain.Enums.ProgramStatus;
import app.taza.domain.LoyaltyProgramEntity;
import app.taza.domain.SubscriptionEntity;
import app.taza.repo.LoyaltyProgramRepository;
import app.taza.repo.SubscriptionRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PlatformFlowTest {

    @Autowired WebApplicationContext context;
    @Autowired LoyaltyProgramRepository programs;
    @Autowired SubscriptionRepository subscriptions;
    private MockMvc mockMvc;
    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @Test
    void tenantIsolationAndStampRules() throws Exception {
        JsonNode owner = register("owner-" + UUID.randomUUID() + "@example.com", "North Cafe");
        JsonNode other = register("other-" + UUID.randomUUID() + "@example.com", "South Cafe");
        String ownerToken = owner.path("accessToken").asString();
        String otherBusiness = other.path("memberships").get(0).path("businessId").asString();

        mockMvc.perform(get("/api/v1/customers").header("Authorization", "Bearer " + ownerToken).header("X-Business-Id", otherBusiness))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("TENANT_FORBIDDEN"));

        UUID businessId = UUID.fromString(owner.path("memberships").get(0).path("businessId").asString());
        LoyaltyProgramEntity program = programs.findByBusinessIdOrderByCreatedAtAsc(businessId).getFirst();
        program.setStampsRequired(1);
        program.setMinPurchaseAmountMinor(500);
        program.setMaxStampsPerDay(1);
        programs.save(program);

        MvcResult enrolled = mockMvc.perform(post("/api/v1/public/enroll/" + program.getPublicSlug())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Sam\",\"marketingConsent\":false}"))
                .andExpect(status().isCreated())
                .andReturn();
        String code = json.readTree(enrolled.getResponse().getContentAsString()).path("publicCode").asString();

        mockMvc.perform(post("/api/v1/loyalty/purchases")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(purchase(code, 100, "low-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligible").value(false))
                .andExpect(jsonPath("$.rejectionReason").value("BELOW_MINIMUM"));

        MvcResult stamped = mockMvc.perform(post("/api/v1/loyalty/purchases")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(purchase(code, 500, "ok-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligible").value(true))
                .andExpect(jsonPath("$.stampsIssued").value(1))
                .andReturn();
        String rewardId = json.readTree(stamped.getResponse().getContentAsString()).path("rewardsEarned").get(0).asString();

        mockMvc.perform(post("/api/v1/loyalty/purchases")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(purchase(code, 500, "ok-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.purchaseId").value(json.readTree(stamped.getResponse().getContentAsString()).path("purchaseId").asString()));

        mockMvc.perform(post("/api/v1/loyalty/purchases")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(purchase(code, 500, "ok-2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rejectionReason").value("DAILY_CAP"));

        mockMvc.perform(post("/api/v1/loyalty/redemptions")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rewardId\":\"" + rewardId + "\",\"idempotencyKey\":\"redeem-1\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/loyalty/redemptions")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rewardId\":\"" + rewardId + "\",\"idempotencyKey\":\"redeem-2\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/billing/entitlements").header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.features[?(@.feature=='loyalty.points')].reason").value("PLAN"));
    }

    @Test
    void webhookIsVerifiedDeduplicatedAndSuspendsOnFailedRenewal() throws Exception {
        JsonNode owner = register("bill-" + UUID.randomUUID() + "@example.com", "Billing Cafe");
        UUID businessId = UUID.fromString(owner.path("memberships").get(0).path("businessId").asString());
        SubscriptionEntity subscription = subscriptions.findByBusinessId(businessId).orElseThrow();
        subscription.setStripeCustomerId("cus_flow");
        subscription.setStripeSubscriptionId("sub_flow");
        subscription.setStatus(app.taza.domain.Enums.SubscriptionStatus.ACTIVE);
        subscriptions.saveAndFlush(subscription);

        String eventId = "evt_" + UUID.randomUUID().toString().replace("-", "");
        String payload = """
                {"id":"%s","object":"event","api_version":"2026-01-01","created":%d,"type":"invoice.payment_failed","data":{"object":{"id":"in_%s","object":"invoice","customer":"cus_flow","subscription":"sub_flow","status":"open","amount_due":1499,"amount_paid":0,"currency":"eur"}}}
                """.formatted(eventId, Instant.now().getEpochSecond(), eventId);
        String signature = stripeSignature(payload);
        mockMvc.perform(post("/api/v1/webhooks/stripe").header("Stripe-Signature", signature).contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/webhooks/stripe").header("Stripe-Signature", signature).contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk());

        SubscriptionEntity updated = subscriptions.findByBusinessId(businessId).orElseThrow();
        assertThat(updated.isRenewalPaymentOutstanding()).isTrue();
        assertThat(updated.getStatus()).isEqualTo(app.taza.domain.Enums.SubscriptionStatus.PAST_DUE);

        mockMvc.perform(post("/api/v1/loyalty/purchases")
                        .header("Authorization", "Bearer " + owner.path("accessToken").asString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(purchase("missing", 500, "blocked")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("SUBSCRIPTION_INACTIVE"));

        mockMvc.perform(post("/api/v1/webhooks/stripe").header("Stripe-Signature", "t=1,v1=deadbeef").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unfinishedCampaignIsNotExposedAsAvailable() throws Exception {
        JsonNode owner = register("pro-" + UUID.randomUUID() + "@example.com", "Pro Cafe");
        SubscriptionEntity subscription = subscriptions.findByBusinessId(UUID.fromString(owner.path("memberships").get(0).path("businessId").asString())).orElseThrow();
        subscription.setPlanId(UUID.fromString("10000000-0000-4000-8000-000000000003"));
        subscriptions.saveAndFlush(subscription);
        mockMvc.perform(post("/api/v1/campaigns")
                        .header("Authorization", "Bearer " + owner.path("accessToken").asString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"BIRTHDAY_REWARD\",\"name\":\"Birthday\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.details.reason").value("NOT_IMPLEMENTED"));
    }

    private JsonNode register(String email, String business) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Owner\",\"email\":\"" + email + "\",\"password\":\"TazaDev123!\",\"businessName\":\"" + business + "\",\"planCode\":\"ESSENTIAL\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString());
    }

    private static String purchase(String code, long amount, String key) {
        return "{\"code\":\"" + code + "\",\"amountMinor\":" + amount + ",\"idempotencyKey\":\"" + key + "\"}";
    }

    private static String stripeSignature(String payload) throws Exception {
        long timestamp = Instant.now().getEpochSecond();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("whsec_test_secret_value_for_unit_tests".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String hex = HexFormat.of().formatHex(mac.doFinal((timestamp + "." + payload).getBytes(StandardCharsets.UTF_8)));
        return "t=" + timestamp + ",v1=" + hex;
    }
}
