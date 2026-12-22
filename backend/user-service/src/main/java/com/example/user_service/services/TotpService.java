package com.example.user_service.services;

import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Service;

@Service
public class TotpService {

    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final String ISSUER = "Neo4flix";
    private static final int SECRET_BYTES = 20;
    private static final int TIME_STEP_SECONDS = 30;
    private static final int ALLOWED_TIME_STEP_OFFSET = 1;
    private static final int CODE_MODULO = 1_000_000;

    private final SecureRandom secureRandom = new SecureRandom();

    public String generateSecret() {
        byte[] secret = new byte[SECRET_BYTES];
        secureRandom.nextBytes(secret);
        return base32Encode(secret);
    }

    public String buildOtpAuthUri(String secret, String accountLabel) {
        String label = urlEncode(ISSUER + ":" + accountLabel);
        String issuer = urlEncode(ISSUER);
        return "otpauth://totp/%s?secret=%s&issuer=%s&algorithm=SHA1&digits=6&period=%d"
                .formatted(label, secret, issuer, TIME_STEP_SECONDS);
    }

    public boolean verifyCode(String secret, String code) {
        if (secret == null || secret.isBlank() || code == null) {
            return false;
        }

        String normalizedCode = code.trim();
        if (!normalizedCode.matches("\\d{6}")) {
            return false;
        }

        byte[] key;
        try {
            key = base32Decode(secret);
        } catch (IllegalArgumentException exception) {
            return false;
        }

        long currentStep = Instant.now().getEpochSecond() / TIME_STEP_SECONDS;
        for (long step = currentStep - ALLOWED_TIME_STEP_OFFSET;
                step <= currentStep + ALLOWED_TIME_STEP_OFFSET;
                step++) {
            String expectedCode = generateCode(key, step);
            if (MessageDigest.isEqual(
                    expectedCode.getBytes(StandardCharsets.UTF_8),
                    normalizedCode.getBytes(StandardCharsets.UTF_8))) {
                return true;
            }
        }
        return false;
    }

    private String generateCode(byte[] key, long timeStep) {
        byte[] time = ByteBuffer.allocate(Long.BYTES).putLong(timeStep).array();

        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] hash = mac.doFinal(time);

            int offset = hash[hash.length - 1] & 0x0f;
            int binary = ((hash[offset] & 0x7f) << 24)
                    | ((hash[offset + 1] & 0xff) << 16)
                    | ((hash[offset + 2] & 0xff) << 8)
                    | (hash[offset + 3] & 0xff);

            return String.format(Locale.ROOT, "%06d", binary % CODE_MODULO);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Impossible de générer le code TOTP", exception);
        }
    }

    private String base32Encode(byte[] data) {
        StringBuilder encoded = new StringBuilder();
        int buffer = 0;
        int bitsLeft = 0;

        for (byte value : data) {
            buffer = (buffer << 8) | (value & 0xff);
            bitsLeft += 8;

            while (bitsLeft >= 5) {
                encoded.append(BASE32_ALPHABET.charAt((buffer >> (bitsLeft - 5)) & 0x1f));
                bitsLeft -= 5;
            }
        }

        if (bitsLeft > 0) {
            encoded.append(BASE32_ALPHABET.charAt((buffer << (5 - bitsLeft)) & 0x1f));
        }

        return encoded.toString();
    }

    private byte[] base32Decode(String encoded) {
        String normalized = encoded.replace("=", "")
                .replace(" ", "")
                .toUpperCase(Locale.ROOT);
        ByteArrayOutputStream decoded = new ByteArrayOutputStream();
        int buffer = 0;
        int bitsLeft = 0;

        for (char character : normalized.toCharArray()) {
            int value = BASE32_ALPHABET.indexOf(character);
            if (value < 0) {
                throw new IllegalArgumentException("Secret Base32 invalide");
            }

            buffer = (buffer << 5) | value;
            bitsLeft += 5;

            if (bitsLeft >= 8) {
                decoded.write((buffer >> (bitsLeft - 8)) & 0xff);
                bitsLeft -= 8;
            }
        }

        return decoded.toByteArray();
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
