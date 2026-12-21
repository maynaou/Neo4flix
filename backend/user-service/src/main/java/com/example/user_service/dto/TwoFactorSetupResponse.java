package com.example.user_service.dto;

public record TwoFactorSetupResponse(String secret, String otpauthUri) {}
