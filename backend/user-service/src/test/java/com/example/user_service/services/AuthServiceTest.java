package com.example.user_service.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.user_service.config.CustomUserDetails;
import com.example.user_service.dto.AuthResponse;
import com.example.user_service.dto.LoginRequest;
import com.example.user_service.dto.RegisterRequest;
import com.example.user_service.entities.Auth;
import com.example.user_service.enums.Role;
import com.example.user_service.exception.TwoFactorException;
import com.example.user_service.exception.UserAlreadyExistsException;
import com.example.user_service.mappers.UserMapper;
import com.example.user_service.repository.AuthRepository;
import com.example.user_service.repository.RefreshTokenRepository;
import com.example.user_service.security.PasswordPolicy;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private AuthRepository authRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private TokenService tokenService;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private UserMapper userMapper;
    @Mock private PasswordPolicy passwordPolicy;
    @Mock private TotpService totpService;
    @InjectMocks private AuthService authService;

    @Test
    void registerNormalizesCredentialsAndSavesUser() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("  ada  ");
        request.setEmail("  ADA@Example.com ");
        request.setPassword("StrongPassword1!");
        Auth mapped = Auth.builder().build();
        when(authRepository.existsByUsername("ada")).thenReturn(false);
        when(authRepository.existsByEmail("ada@example.com")).thenReturn(false);
        when(userMapper.toEntity(request)).thenReturn(mapped);
        when(passwordEncoder.encode("StrongPassword1!")).thenReturn("encoded");

        authService.register(request);

        verify(passwordPolicy).validate("StrongPassword1!");
        assertEquals("ada", mapped.getUsername());
        assertEquals("ada@example.com", mapped.getEmail());
        assertEquals("encoded", mapped.getPassword());
        verify(authRepository).save(mapped);
    }

    @Test
    void registerRejectsExistingUsernameOrEmail() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("ada");
        request.setEmail("ada@example.com");
        request.setPassword("StrongPassword1!");
        when(authRepository.existsByUsername("ada")).thenReturn(true);

        assertThrows(UserAlreadyExistsException.class, () -> authService.register(request));
    }

    @Test
    void loginRequiresTwoFactorCodeWhenEnabled() {
        Auth user = Auth.builder().id("u1").username("ada").role(Role.USER)
                .twoFactorEnabled(true).twoFactorSecret("SECRET").build();
        CustomUserDetails details = new CustomUserDetails(user);
        Authentication authentication = org.mockito.Mockito.mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(details);
        when(authenticationManager.authenticate(org.mockito.ArgumentMatchers.any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);
        LoginRequest request = new LoginRequest();
        request.setIdentifier("ada");
        request.setPassword("password");

        assertThrows(TwoFactorException.class, () -> authService.login(request));
    }

    @Test
    void loginGeneratesTokensAndMapsResponse() {
        Auth user = Auth.builder().id("u1").username("ada").role(Role.USER).twoFactorEnabled(false).build();
        CustomUserDetails details = new CustomUserDetails(user);
        Authentication authentication = org.mockito.Mockito.mock(Authentication.class);
        AuthResponse response = AuthResponse.builder().accessToken("access").refreshToken("refresh").build();
        when(authentication.getPrincipal()).thenReturn(details);
        when(authenticationManager.authenticate(org.mockito.ArgumentMatchers.any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);
        when(tokenService.generateToken("u1", "ROLE_USER")).thenReturn("access");
        when(tokenService.createRefreshToken("u1")).thenReturn("refresh");
        when(userMapper.toAuthResponse("access", "refresh")).thenReturn(response);
        LoginRequest request = new LoginRequest();
        request.setIdentifier("ada");
        request.setPassword("password");

        assertEquals(response, authService.login(request));
    }

    @Test
    void logoutRevokesRefreshToken() {
        authService.logout("raw-token");

        verify(tokenService).revokeToken("raw-token");
    }
}
