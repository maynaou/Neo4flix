package com.example.user_service.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.user_service.dto.MeResponse;
import com.example.user_service.dto.UpdateMeRequest;
import com.example.user_service.entities.Auth;
import com.example.user_service.enums.Role;
import com.example.user_service.exception.UserNotFoundException;
import com.example.user_service.mappers.UserMapper;
import com.example.user_service.repository.AuthRepository;
import com.example.user_service.repository.RefreshTokenRepository;
import com.example.user_service.security.PasswordPolicy;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock private AuthRepository authRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private Neo4jClient neo4jClient;
    @Mock private UserMapper userMapper;
    @Mock private PasswordPolicy passwordPolicy;
    @Mock private TotpService totpService;
    @InjectMocks private ProfileService profileService;

    @Test
    void getMeMapsExistingUser() {
        Auth user = Auth.builder().id("u1").username("ada").email("ada@neo4flix.com").role(Role.USER).build();
        MeResponse response = new MeResponse("u1", "ada", "ada@neo4flix.com", Role.USER, false);
        when(authRepository.findById("u1")).thenReturn(Optional.of(user));
        when(userMapper.toMeResponse(user)).thenReturn(response);

        assertEquals(response, profileService.getMe("u1"));
    }

    @Test
    void getMeThrowsWhenUserIsMissing() {
        when(authRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> profileService.getMe("missing"));
    }

    @Test
    void updateMeChangesPasswordAndRevokesRefreshTokens() {
        Auth user = Auth.builder().id("u1").username("ada").email("ada@neo4flix.com")
                .password("old-hash").role(Role.USER).build();
        UpdateMeRequest request = new UpdateMeRequest("ada", "ada@neo4flix.com",
                "OldPassword1!", "NewPassword2!");
        MeResponse response = new MeResponse("u1", "ada", "ada@neo4flix.com", Role.USER, false);
        when(authRepository.findById("u1")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("OldPassword1!", "old-hash")).thenReturn(true);
        when(passwordEncoder.encode("NewPassword2!")).thenReturn("new-hash");
        when(authRepository.save(user)).thenReturn(user);
        when(userMapper.toMeResponse(user)).thenReturn(response);

        assertEquals(response, profileService.updateMe("u1", request));

        verify(passwordPolicy).validate("NewPassword2!");
        verify(refreshTokenRepository).deleteByUserId("u1");
        assertEquals("new-hash", user.getPassword());
    }

    @Test
    void setupTwoFactorStoresSecretAndReturnsUri() {
        Auth user = Auth.builder().id("u1").email("ada@neo4flix.com").twoFactorEnabled(false).build();
        when(authRepository.findById("u1")).thenReturn(Optional.of(user));
        when(totpService.generateSecret()).thenReturn("SECRET");
        when(totpService.buildOtpAuthUri("SECRET", "ada@neo4flix.com"))
                .thenReturn("otpauth://totp/test");

        var response = profileService.setupTwoFactor("u1");

        assertEquals("SECRET", response.secret());
        assertEquals("otpauth://totp/test", response.otpauthUri());
        verify(authRepository).save(user);
    }
}
