package edu.campusshield.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class CryptoAndTimeUtils {

    private static final String REF_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int REF_LENGTH = 6;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    private CryptoAndTimeUtils() {}

    public static String generatePublicRef(OffsetDateTime now) {
        StringBuilder sb = new StringBuilder(REF_LENGTH);
        for (int i = 0; i < REF_LENGTH; i++) {
            sb.append(REF_ALPHABET.charAt(RANDOM.nextInt(REF_ALPHABET.length())));
        }
        return String.format("CS-%04d-%s", now.getYear(), sb);
    }

    public static String generateTokenHex16() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return HEX.formatHex(bytes);
    }

    public static String sha256Hex(String raw) {
        return sha256Hex(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HEX.formatHex(md.digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public static String hmacSha256Hex(String value, String pepper) {
        if (value == null || value.isBlank() || pepper == null || pepper.isBlank()) {
            return null;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(pepper.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HEX.formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("HmacSHA256 failure", e);
        }
    }

    public static int[] campusHourAndDow(OffsetDateTime occurredAt, String campusTimezone) {
        ZoneId zone = ZoneId.of(campusTimezone);
        ZonedDateTime local = occurredAt.atZoneSameInstant(zone);
        // DayOfWeek.getValue(): 1=Monday..7=Sunday -> 0..6 matching Python weekday() & EXTRACT(ISODOW)-1
        return new int[] {local.getHour(), local.getDayOfWeek().getValue() - 1};
    }

    public static double haversineMetres(double lat1, double lon1, double lat2, double lon2) {
        double radiusM = 6_371_000.0;
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double dPhi = Math.toRadians(lat2 - lat1);
        double dLambda = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(dPhi / 2.0), 2)
                + Math.cos(phi1) * Math.cos(phi2) * Math.pow(Math.sin(dLambda / 2.0), 2);
        return 2.0 * radiusM * Math.asin(Math.min(1.0, Math.sqrt(a)));
    }
}
