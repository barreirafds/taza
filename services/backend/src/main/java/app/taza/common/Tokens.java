package app.taza.common;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;

public final class Tokens {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final char[] CODE = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

    private Tokens() {}

    public static String randomUrlToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    public static String sha256(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    public static String publicCode() {
        char[] value = new char[20];
        byte[] bytes = new byte[20];
        RANDOM.nextBytes(bytes);
        for (int i = 0; i < value.length; i++) {
            value[i] = CODE[bytes[i] & 0x1F];
        }
        return new String(value);
    }

    public static String slug(String name) {
        String base = name == null ? "" : name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
        base = base.replaceAll("^-+", "").replaceAll("-+$", "");
        if (base.isBlank()) {
            base = "business";
        }
        if (base.length() > 48) {
            base = base.substring(0, 48).replaceAll("-+$", "");
        }
        return base;
    }
}
