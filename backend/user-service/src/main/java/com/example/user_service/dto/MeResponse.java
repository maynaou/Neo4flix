package com.example.user_service.dto;

import com.example.user_service.enums.Role;

public record MeResponse(
        String id,
        String username,
        String email,
        Role role,
        boolean twoFactorEnabled) {}
