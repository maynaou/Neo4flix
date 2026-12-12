package com.example.user_service.services;

import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.user_service.dto.ProfileResponse;
import com.example.user_service.dto.UpdateProfileRequest;
import com.example.user_service.entities.Auth;
import com.example.user_service.exception.InvalidCurrentPasswordException;
import com.example.user_service.exception.UserAlreadyExistsException;
import com.example.user_service.exception.UserNotFoundException;
import com.example.user_service.repository.AuthRepository;
import com.example.user_service.repository.RefreshTokenRepository;

@Service
public class ProfileService {

    private final AuthRepository authRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final Neo4jClient neo4jClient;

    public ProfileService(
            AuthRepository authRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            Neo4jClient neo4jClient) {
        this.authRepository = authRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.neo4jClient = neo4jClient;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(String userId) {
        return toResponse(findUser(userId));
    }

    @Transactional
    public ProfileResponse updateProfile(String userId, UpdateProfileRequest request) {
        Auth user = findUser(userId);

        if (request.username() != null) {
            authRepository.findByUsername(request.username())
                    .filter(existing -> !existing.getId().equals(userId))
                    .ifPresent(existing -> {
                        throw new UserAlreadyExistsException("Ce nom d'utilisateur est déjà utilisé");
                    });
            user.setUsername(request.username());
        }

        if (request.email() != null) {
            authRepository.findByEmail(request.email())
                    .filter(existing -> !existing.getId().equals(userId))
                    .ifPresent(existing -> {
                        throw new UserAlreadyExistsException("Cette adresse e-mail est déjà utilisée");
                    });
            user.setEmail(request.email());
        }

        if (request.newPassword() != null) {
            if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
                throw new InvalidCurrentPasswordException("Le mot de passe actuel est incorrect");
            }
            user.setPassword(passwordEncoder.encode(request.newPassword()));
        }

        return toResponse(authRepository.save(user));
    }

    @Transactional
    public void deleteProfile(String userId) {
        findUser(userId);
        refreshTokenRepository.deleteByUserId(userId);
        neo4jClient.query("MATCH (user:User {id: $userId}) DETACH DELETE user")
                .bind(userId).to("userId")
                .run();
    }

    private Auth findUser(String userId) {
        return authRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("Utilisateur introuvable"));
    }

    private ProfileResponse toResponse(Auth user) {
        return new ProfileResponse(user.getId(), user.getUsername(), user.getEmail(), user.getRole());
    }
}
