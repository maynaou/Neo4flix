package com.example.user_service.config;

import org.springframework.stereotype.Component;

import com.example.user_service.repository.AuthRepository;

import lombok.RequiredArgsConstructor;

@Component("userSecurity")
@RequiredArgsConstructor
public class UserSecurity {

    private final AuthRepository authRepository;

    public boolean userExists(String userId) {
        return authRepository.existsById(userId);
    }
}
