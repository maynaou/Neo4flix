package com.example.movie_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tmdb")
public record TmdbKeysConfig(
    String apiKey,
    String readAccessToken
) {
}