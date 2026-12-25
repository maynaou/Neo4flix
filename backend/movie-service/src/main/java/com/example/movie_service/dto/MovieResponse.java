package com.example.movie_service.dto;

import java.util.List;


public record MovieResponse(
        String id,
        String title,
        Integer releaseYear,
        String description,
        Integer runtimeMinutes,
        String posterUrl,
        String backdropUrl,
        String videoUrl,
        String subtitleUrl,
        List<String> genres,
        List<String> actors
) {}
