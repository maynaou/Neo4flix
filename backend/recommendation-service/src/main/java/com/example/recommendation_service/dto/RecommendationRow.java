package com.example.recommendation_service.dto;

import java.util.List;

/**
 * Ligne brute issue d'une requête Cypher de recommandation.
 * Convertie en RecommendationItem par le mapper MapStruct.
 */
public record RecommendationRow(
        String id,
        String title,
        Integer releaseYear,
        String posterUrl,
        List<String> genres,
        Double averageRating,
        Double score,
        List<String> reasons) {}
