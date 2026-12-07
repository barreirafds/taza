package app.taza.security;

import app.taza.config.TazaProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final TazaProperties properties;
    private final SecretKey key;

    public JwtService(TazaProperties properties) {
        this.properties = properties;
        byte[] secret = properties.jwt().secret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes.");
        }
        this.key = io.jsonwebtoken.security.Keys.hmacShaKeyFor(secret);
    }

    public String accessToken(UUID userId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(userId.toString())
                .claim("typ", "access")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.jwt().accessTtl())))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public String customerToken(UUID customerId, UUID businessId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(customerId.toString())
                .claim("typ", "customer")
                .claim("biz", businessId.toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.jwt().refreshTtl())))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public long accessTtlSeconds() {
        return properties.jwt().accessTtl().toSeconds();
    }

    public AuthPrincipal parse(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        String type = claims.get("typ", String.class);
        if ("customer".equals(type)) {
            return AuthPrincipal.customer(UUID.fromString(claims.getSubject()), UUID.fromString(claims.get("biz", String.class)));
        }
        return AuthPrincipal.staff(UUID.fromString(claims.getSubject()));
    }
}
