package com.example.user_service.dto;

import java.util.List;

public record WatchListResponse(
        String id,
        String title,
        Integer releaseYear,
        String posterUrl,
        List<String> genres) {}
