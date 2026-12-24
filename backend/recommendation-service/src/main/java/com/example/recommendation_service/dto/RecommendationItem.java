package com.example.recommendation_service.dto;

import java.util.List;

/**
 * Un film recommandé à l'utilisateur, avec sa note moyenne, son score de
 * pertinence et les raisons (interprétables) de la recommandation.
 */
public record RecommendationItem(
        String id,
        String title,
        Integer releaseYear,
        String posterUrl,
        List<String> genres,
        Double averageRating,
        Double score,
        List<String> reasons) {}
