package com.example.user_service.services;

import java.util.Locale;

import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.user_service.dto.MeResponse;
import com.example.user_service.dto.UpdateMeRequest;
import com.example.user_service.entities.Auth;
import com.example.user_service.exception.InvalidCurrentPasswordException;
import com.example.user_service.exception.UserAlreadyExistsException;
import com.example.user_service.exception.UserNotFoundException;
import com.example.user_service.mappers.UserMapper;
import com.example.user_service.repository.AuthRepository;
import com.example.user_service.repository.RefreshTokenRepository;
import com.example.user_service.security.PasswordPolicy;

@Service
public class ProfileService {

    private final AuthRepository authRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final Neo4jClient neo4jClient;
    private final UserMapper userMapper;
    private final PasswordPolicy passwordPolicy;

    public ProfileService(
            AuthRepository authRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            Neo4jClient neo4jClient,
            UserMapper userMapper,
            PasswordPolicy passwordPolicy) {
        this.authRepository = authRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.neo4jClient = neo4jClient;
        this.userMapper = userMapper;
        this.passwordPolicy = passwordPolicy;
    }

    @Transactional(readOnly = true)
    public MeResponse getMe(String userId) {
         Auth user = authRepository.findById(userId).orElseThrow(() -> new UserNotFoundException("Utilisateur introuvable"));
        return userMapper.toMeResponse(user);
    }

    @Transactional
    public MeResponse updateMe(String userId, UpdateMeRequest request) {
        Auth user = authRepository.findById(userId).orElseThrow(() -> new UserNotFoundException("Utilisateur introuvable"));

        String username = request.username() == null ? null : request.username().trim();
        String email = request.email() == null
                ? null
                : request.email().trim().toLowerCase(Locale.ROOT);

        if (username != null) {
            authRepository.findByUsername(username)
                    .filter(existing -> !existing.getId().equals(userId))
                    .ifPresent(existing -> {
                        throw new UserAlreadyExistsException("Ce nom d'utilisateur est déjà utilisé");
                    });
        }

        if (email != null) {
            authRepository.findByEmail(email)
                    .filter(existing -> !existing.getId().equals(userId))
                    .ifPresent(existing -> {
                        throw new UserAlreadyExistsException("Cette adresse e-mail est déjà utilisée");
                    });
        }

        String previousEmail = user.getEmail();

        userMapper.updateEntity(request, user);
        if (username != null) user.setUsername(username);
        if (email != null) user.setEmail(email);

        boolean emailChanged = email != null && !email.equalsIgnoreCase(previousEmail);

        boolean passwordChanged = false;
        if (request.newPassword() != null) {
            if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
                throw new InvalidCurrentPasswordException("Le mot de passe actuel est incorrect");
            }
            passwordPolicy.validate(request.newPassword());
            user.setPassword(passwordEncoder.encode(request.newPassword()));
            passwordChanged = true;
        }

        Auth saved = authRepository.save(user);

        if (passwordChanged || emailChanged) {
            refreshTokenRepository.deleteByUserId(userId);
        }

        return userMapper.toMeResponse(saved);
    }

    @Transactional
    public void deleteMe(String userId) {
        authRepository.findById(userId).orElseThrow(() -> new UserNotFoundException("Utilisateur introuvable"));
        refreshTokenRepository.deleteByUserId(userId);
        neo4jClient.query("MATCH (user:User {id: $userId}) DETACH DELETE user")
                .bind(userId).to("userId")
                .run();
    }

}
