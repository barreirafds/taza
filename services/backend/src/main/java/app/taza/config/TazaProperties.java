package app.taza.config;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "taza")
public record TazaProperties(
        Jwt jwt,
        Cors cors,
        Stripe stripe,
        Apple apple,
        Google google,
        Storage storage,
        Mail mail,
        Urls urls,
        boolean devSeed) {

    public record Jwt(String secret, Duration accessTtl, Duration refreshTtl) {}

    public record Cors(List<String> allowedOrigins) {}

    public record Stripe(
            String secretKey,
            String publishableKey,
            String webhookSecret,
            String successUrl,
            String cancelUrl,
            String portalReturnUrl,
            int trialDays,
            Prices prices) {

        public boolean credentialsPresent() {
            return secretKey != null && !secretKey.isBlank();
        }

        public Optional<PriceRef> priceFor(String planCode, String interval) {
            if (planCode == null || interval == null || prices == null) {
                return Optional.empty();
            }
            String code = planCode.toUpperCase(Locale.ROOT);
            String every = interval.toUpperCase(Locale.ROOT);
            String priceId = switch (code + ":" + every) {
                case "ESSENTIAL:MONTHLY" -> prices.essentialMonthly();
                case "ESSENTIAL:YEARLY" -> prices.essentialYearly();
                case "PRO:MONTHLY" -> prices.proMonthly();
                case "PRO:YEARLY" -> prices.proYearly();
                case "BUSINESS:MONTHLY" -> prices.businessMonthly();
                case "BUSINESS:YEARLY" -> prices.businessYearly();
                default -> null;
            };
            if (priceId == null || priceId.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new PriceRef(code, every, priceId));
        }

        public Optional<PriceRef> planForPrice(String priceId) {
            if (priceId == null || priceId.isBlank() || prices == null) {
                return Optional.empty();
            }
            if (priceId.equals(prices.essentialMonthly())) return Optional.of(new PriceRef("ESSENTIAL", "MONTHLY", priceId));
            if (priceId.equals(prices.essentialYearly())) return Optional.of(new PriceRef("ESSENTIAL", "YEARLY", priceId));
            if (priceId.equals(prices.proMonthly())) return Optional.of(new PriceRef("PRO", "MONTHLY", priceId));
            if (priceId.equals(prices.proYearly())) return Optional.of(new PriceRef("PRO", "YEARLY", priceId));
            if (priceId.equals(prices.businessMonthly())) return Optional.of(new PriceRef("BUSINESS", "MONTHLY", priceId));
            if (priceId.equals(prices.businessYearly())) return Optional.of(new PriceRef("BUSINESS", "YEARLY", priceId));
            return Optional.empty();
        }
    }

    public record Prices(
            String essentialMonthly,
            String essentialYearly,
            String proMonthly,
            String proYearly,
            String businessMonthly,
            String businessYearly) {}

    public record PriceRef(String planCode, String interval, String priceId) {}

    public record Apple(
            String teamId,
            String passTypeId,
            String certificatePath,
            String certificatePassword,
            String wwdrCertificatePath,
            String webServiceUrl) {

        public boolean credentialsPresent() {
            return notBlank(teamId)
                    && notBlank(passTypeId)
                    && notBlank(certificatePath)
                    && certificatePassword != null
                    && notBlank(wwdrCertificatePath);
        }
    }

    public record Google(String issuerId, String credentialsPath) {
        public boolean credentialsPresent() {
            return notBlank(issuerId) && notBlank(credentialsPath);
        }
    }

    public record Storage(String directory, String publicBaseUrl) {}

    public record Mail(String from, String host, int port) {
        public boolean smtpConfigured() {
            return notBlank(host);
        }
    }

    public record Urls(
            String businessDashboard,
            String adminDashboard,
            String marketing,
            String customerPortal,
            String backend) {}

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
