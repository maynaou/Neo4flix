package com.example.recommendation_service.web;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.recommendation_service.dto.PageResponse;
import com.example.recommendation_service.dto.RecommendationItem;
import com.example.recommendation_service.services.RecommendationService;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/recommendation")
@Validated
public class RecommendationController {

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    /**
     * Recommandations personnalisées pour l'utilisateur authentifié.
     * Combine content-based (genres des films aimés) et collaborative filtering
     * (utilisateurs aux goûts proches), avec filtres optionnels genre et année.
     */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<PageResponse<RecommendationItem>> getRecommendations(
            @AuthenticationPrincipal String userId,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok(recommendationService.getRecommendations(userId, genre, year, page, size));
    }

    /**
     * Films similaires à un film donné (même genre, pondérés par note moyenne).
     */
    @GetMapping("/similar/{movieId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<PageResponse<RecommendationItem>> getSimilarMovies(
            @PathVariable String movieId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok(recommendationService.getSimilarMovies(movieId, page, size));
    }
}
