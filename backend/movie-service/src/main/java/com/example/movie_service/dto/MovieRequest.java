package com.example.movie_service.dto;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record MovieRequest(
        @NotBlank String title,
        @NotNull Integer releaseYear,
        String description,
        Integer runtimeMinutes,
        String posterUrl,
        String backdropUrl,
        String videoUrl,
        String subtitleUrl,
        List<@NotNull @NotBlank String> genres,
        List<@NotNull @NotBlank String> actors) {
}

