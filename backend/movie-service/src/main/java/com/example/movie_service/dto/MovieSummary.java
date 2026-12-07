package com.example.movie_service.dto;

import java.util.List;

public record MovieSummary(
        String id,
        String title,
        Integer releaseYear,
        String posterUrl,
        List<String> genres) {}