package app.taza.platform;

import app.taza.config.TazaProperties;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("prod")
public class ProductionSafety {

    private final TazaProperties properties;

    public ProductionSafety(TazaProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    void verify() {
        if (!properties.stripe().credentialsPresent() || !properties.stripe().secretKey().startsWith("sk_live_")) {
            throw new IllegalStateException("Production requires a live Stripe secret key. Mock billing is disabled.");
        }
        if (properties.jwt().secret() == null || properties.jwt().secret().length() < 32 || properties.jwt().secret().contains("dev-only")) {
            throw new IllegalStateException("Production requires a JWT_SECRET of at least 32 characters.");
        }
        if (properties.devSeed()) {
            throw new IllegalStateException("Development seed data cannot run in production.");
        }
    }
}
