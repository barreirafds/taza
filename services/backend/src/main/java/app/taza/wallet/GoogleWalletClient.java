package app.taza.wallet;

import app.taza.common.Json;
import app.taza.config.TazaProperties;
import app.taza.wallet.WalletService.PassSnapshot;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
public class GoogleWalletClient {

    private final HttpClient http = HttpClient.newHttpClient();

    public String saveLink(PassSnapshot snapshot) {
        try {
            JsonNode credentials = credentials(snapshot.properties().google());
            String objectId = snapshot.properties().google().issuerId() + "." + snapshot.pass().getSerialNumber();
            String classId = snapshot.properties().google().issuerId() + "." + snapshot.program().getId();
            ensureClass(snapshot, credentials, classId);
            Map<String, Object> object = loyaltyObject(snapshot, objectId, classId);
            String jwt = sign(credentials, Map.of(
                    "iss", credentials.path("client_email").asString(),
                    "aud", "google",
                    "typ", "savetowallet",
                    "iat", Instant.now().getEpochSecond(),
                    "payload", Map.of("loyaltyObjects", java.util.List.of(object))));
            return "https://pay.google.com/gp/v/save/" + jwt;
        } catch (RuntimeException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("Google Wallet link could not be signed.", exception);
        }
    }

    public void patchObject(PassSnapshot snapshot) {
        try {
            JsonNode credentials = credentials(snapshot.properties().google());
            String classId = snapshot.properties().google().issuerId() + "." + snapshot.program().getId();
            String objectId = snapshot.properties().google().issuerId() + "." + snapshot.pass().getSerialNumber();
            ensureClass(snapshot, credentials, classId);
            String token = accessToken(credentials);
            String body = Json.write(loyaltyObject(snapshot, objectId, classId));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://walletobjects.googleapis.com/walletobjects/v1/loyaltyObject/" + URLEncoder.encode(objectId, StandardCharsets.UTF_8)))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 404) {
                HttpRequest create = HttpRequest.newBuilder()
                        .uri(URI.create("https://walletobjects.googleapis.com/walletobjects/v1/loyaltyObject"))
                        .header("Authorization", "Bearer " + token)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();
                HttpResponse<String> created = http.send(create, HttpResponse.BodyHandlers.ofString());
                if (created.statusCode() >= 300) {
                    throw new IllegalStateException("Google Wallet object was not created (" + created.statusCode() + ").");
                }
            } else if (response.statusCode() >= 300) {
                throw new IllegalStateException("Google Wallet object was not updated (" + response.statusCode() + ").");
            }
        } catch (RuntimeException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("Google Wallet update failed.", exception);
        }
    }

    private void ensureClass(PassSnapshot snapshot, JsonNode credentials, String classId) throws Exception {
        String token = accessToken(credentials);
        Map<String, Object> loyaltyClass = new LinkedHashMap<>();
        loyaltyClass.put("id", classId);
        loyaltyClass.put("issuerName", snapshot.business().getName());
        loyaltyClass.put("reviewStatus", "UNDER_REVIEW");
        loyaltyClass.put("programName", snapshot.program().getName());
        String body = Json.write(loyaltyClass);
        HttpRequest get = HttpRequest.newBuilder()
                .uri(URI.create("https://walletobjects.googleapis.com/walletobjects/v1/loyaltyClass/" + URLEncoder.encode(classId, StandardCharsets.UTF_8)))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        HttpResponse<String> existing = http.send(get, HttpResponse.BodyHandlers.ofString());
        if (existing.statusCode() == 200) {
            return;
        }
        HttpRequest create = HttpRequest.newBuilder()
                .uri(URI.create("https://walletobjects.googleapis.com/walletobjects/v1/loyaltyClass"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> created = http.send(create, HttpResponse.BodyHandlers.ofString());
        if (created.statusCode() >= 300) {
            throw new IllegalStateException("Google Wallet class was not created (" + created.statusCode() + ").");
        }
    }

    private Map<String, Object> loyaltyObject(PassSnapshot snapshot, String objectId, String classId) {
        Map<String, Object> object = new LinkedHashMap<>();
        object.put("id", objectId);
        object.put("classId", classId);
        object.put("state", "ACTIVE");
        object.put("accountId", snapshot.customer().getPublicCode());
        object.put("accountName", snapshot.customer().getFirstName() == null ? "Member" : snapshot.customer().getFirstName());
        object.put("loyaltyPoints", Map.of(
                "label", "Stamps",
                "balance", Map.of("string", snapshot.card().getStampBalance() + "/" + snapshot.program().getStampsRequired())));
        object.put("barcode", Map.of("type", "QR_CODE", "value", snapshot.customer().getPublicCode(), "alternateText", snapshot.customer().getPublicCode()));
        return object;
    }

    private String accessToken(JsonNode credentials) throws Exception {
        String assertion = sign(credentials, Map.of(
                "iss", credentials.path("client_email").asString(),
                "scope", "https://www.googleapis.com/auth/wallet_object.issuer",
                "aud", "https://oauth2.googleapis.com/token",
                "iat", Instant.now().getEpochSecond(),
                "exp", Instant.now().plusSeconds(3600).getEpochSecond()));
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://oauth2.googleapis.com/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("grant_type=" + URLEncoder.encode("urn:ietf:params:oauth:grant-type:jwt-bearer", StandardCharsets.UTF_8) + "&assertion=" + URLEncoder.encode(assertion, StandardCharsets.UTF_8)))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 300) {
            throw new IllegalStateException("Google access token was refused.");
        }
        return Json.read(response.body()).path("access_token").asString();
    }

    private String sign(JsonNode credentials, Map<String, ?> claims) throws Exception {
        String header = base64(Json.write(Map.of("alg", "RS256", "typ", "JWT")).getBytes(StandardCharsets.UTF_8));
        String body = base64(Json.write(claims).getBytes(StandardCharsets.UTF_8));
        String unsigned = header + "." + body;
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(privateKey(credentials.path("private_key").asString()));
        signature.update(unsigned.getBytes(StandardCharsets.UTF_8));
        return unsigned + "." + base64(signature.sign());
    }

    private PrivateKey privateKey(String pem) throws Exception {
        String cleaned = pem.replace("-----BEGIN PRIVATE KEY-----", "").replace("-----END PRIVATE KEY-----", "").replaceAll("\\s", "");
        byte[] decoded = Base64.getDecoder().decode(cleaned);
        return KeyFactory.getInstance("RSA").generatePrivate(new java.security.spec.PKCS8EncodedKeySpec(decoded));
    }

    private JsonNode credentials(TazaProperties.Google google) throws Exception {
        return Json.read(Files.readString(Path.of(google.credentialsPath())));
    }

    private static String base64(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }
}
