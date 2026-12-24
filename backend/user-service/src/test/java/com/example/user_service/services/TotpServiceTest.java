package com.example.user_service.services;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TotpServiceTest {

    private final TotpService totpService = new TotpService();

    @Test
    void generateSecretReturnsValidBase32() {
        String secret = totpService.generateSecret();

        assertNotNull(secret);
        assertTrue(secret.matches("[A-Z2-7]+"));
        assertTrue(secret.length() > 20);
    }

    @Test
    void buildOtpAuthUriContainsIssuerSecretAndPeriod() {
        String uri = totpService.buildOtpAuthUri("JBSWY3DPEHPK3PXP", "ada@example.com");

        assertTrue(uri.startsWith("otpauth://totp/"));
        assertTrue(uri.contains("secret=JBSWY3DPEHPK3PXP"));
        assertTrue(uri.contains("issuer=Neo4flix"));
        assertTrue(uri.contains("period=30"));
    }

    @Test
    void verifyCodeRejectsMissingInvalidAndMalformedValues() {
        assertFalse(totpService.verifyCode(null, "123456"));
        assertFalse(totpService.verifyCode("SECRET", null));
        assertFalse(totpService.verifyCode("SECRET", "12345"));
        assertFalse(totpService.verifyCode("SECRET!", "123456"));
    }
}
