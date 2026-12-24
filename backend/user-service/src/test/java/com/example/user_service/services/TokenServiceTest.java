package com.example.user_service.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import com.example.user_service.entities.RefreshToken;
import com.example.user_service.exception.InvalidRefreshTokenException;
import com.example.user_service.repository.RefreshTokenRepository;

@ExtendWith(MockitoExtension.class)
class TokenServiceTest {

    @Mock private JwtEncoder jwtEncoder;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @InjectMocks private TokenService tokenService;

    @Test
    void generateTokenEncodesJwtClaims() {
        Jwt jwt = new Jwt("access-token", Instant.now(), Instant.now().plusSeconds(300),
                java.util.Map.of("alg", "RS256"), java.util.Map.of("scope", "ROLE_USER"));
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(jwt);

        assertEquals("access-token", tokenService.generateToken("u1", "ROLE_USER"));
    }

    @Test
    void createRefreshTokenSavesHashAndReturnsRawToken() {
        String raw = tokenService.createRefreshToken("u1");

        assertNotEquals("", raw);
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void verifyTokenRejectsExpiredToken() {
        RefreshToken token = RefreshToken.builder()
                .id("t1").userId("u1").tokenHash("hash")
                .expiryDate(Instant.now().minusSeconds(60)).build();
        when(refreshTokenRepository.findByTokenHash(any(String.class)))
                .thenReturn(java.util.Optional.of(token));

        assertThrows(InvalidRefreshTokenException.class,
                () -> tokenService.verifyToken("expired"));
        verify(refreshTokenRepository).delete(token);
    }
}
