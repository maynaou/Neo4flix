package com.example.user_service.services;

import java.util.Locale;
import java.util.stream.Collectors;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.example.user_service.config.CustomUserDetails;
import com.example.user_service.dto.AuthResponse;
import com.example.user_service.dto.LoginRequest;
import com.example.user_service.dto.RegisterRequest;
import com.example.user_service.entities.Auth;
import com.example.user_service.entities.RefreshToken;
import com.example.user_service.exception.UserAlreadyExistsException;
import com.example.user_service.exception.UserNotFoundException;
import com.example.user_service.mappers.UserMapper;
import com.example.user_service.repository.AuthRepository;
import com.example.user_service.repository.RefreshTokenRepository;
import com.example.user_service.security.PasswordPolicy;

@Service
public class AuthService {

    AuthRepository authRepository;
    PasswordEncoder passwordEncoder;
    AuthenticationManager authenticationManager;
    TokenService tokenService;
    RefreshTokenRepository refreshTokenRepository;
    UserMapper userMapper;
    PasswordPolicy passwordPolicy;

    public AuthService(AuthRepository authRepository, PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            TokenService tokenService, RefreshTokenRepository refreshTokenRepository,
            UserMapper userMapper, PasswordPolicy passwordPolicy) {
        this.authRepository = authRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.tokenService = tokenService;
        this.refreshTokenRepository = refreshTokenRepository;
        this.userMapper = userMapper;
        this.passwordPolicy = passwordPolicy;
    }

    public void register(RegisterRequest registerRequest) {
        passwordPolicy.validate(registerRequest.getPassword());

        String username = registerRequest.getUsername().trim();
        String email = registerRequest.getEmail().trim().toLowerCase(Locale.ROOT);

        if (authRepository.existsByUsername(username)) {
            throw new UserAlreadyExistsException("Username already exists");
        }

        if (authRepository.existsByEmail(email)) {
            throw new UserAlreadyExistsException("Email already exists");
        }

        Auth authRegister = userMapper.toEntity(registerRequest);
        authRegister.setUsername(username);
        authRegister.setEmail(email);
        authRegister.setPassword(passwordEncoder.encode(registerRequest.getPassword()));

        authRepository.save(authRegister);
    }

    public AuthResponse login(LoginRequest loginRequest) {
          Authentication authentication = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(loginRequest.getIdentifier(), loginRequest.getPassword()));
          CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
          String scopes = user.getAuthorities().stream().map(auth -> auth.getAuthority()).collect(Collectors.joining(" "));

          String accessToken = tokenService.generateToken(user.getId(), scopes);
          RefreshToken refreshToken = tokenService.createRefreshToken(user.getId());

          return userMapper.toAuthResponse(accessToken, refreshToken.getToken());
    }

    public AuthResponse refresh(String refreshToken) {
          RefreshToken token = tokenService.verifyToken(refreshToken);
          Auth user = authRepository.findById(token.getUserId()).orElseThrow(() -> new UserNotFoundException("User not found"));
          String scopes = "ROLE_" + user.getRole().toString();
          String accessToken = tokenService.generateToken(token.getUserId(), scopes);
          RefreshToken newRefreshToken = tokenService.createRefreshToken(user.getId());
          refreshTokenRepository.deleteById(token.getId());
          return userMapper.toAuthResponse(accessToken, newRefreshToken.getToken());
    }

    public void logout(String refreshToken) {
        refreshTokenRepository.findByToken(refreshToken).ifPresent(refreshTokenRepository::delete);
    }

}
