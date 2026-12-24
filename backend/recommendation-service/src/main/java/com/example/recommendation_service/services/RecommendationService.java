package com.example.recommendation_service.services;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.example.recommendation_service.dto.PageResponse;
import com.example.recommendation_service.dto.RecommendationItem;
import com.example.recommendation_service.dto.RecommendationRow;
import com.example.recommendation_service.exception.ResourceNotFoundException;
import com.example.recommendation_service.mappers.RecommendationMapper;
import com.example.recommendation_service.repository.RecommendationRepository;

@Service
public class RecommendationService {

    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final RecommendationRepository recommendationRepository;
    private final RecommendationMapper recommendationMapper;

    public RecommendationService(
            RecommendationRepository recommendationRepository,
            RecommendationMapper recommendationMapper) {
        this.recommendationRepository = recommendationRepository;
        this.recommendationMapper = recommendationMapper;
    }

    public PageResponse<RecommendationItem> getRecommendations(
            String userId, String genre, Integer year, int page, int size) {
        Pageable pageable = toPageable(page, size);
        Page<RecommendationRow> rows =
                recommendationRepository.findRecommendations(userId, genre, year, pageable);
        return PageResponse.from(rows.map(recommendationMapper::toItem));
    }

    public PageResponse<RecommendationItem> getSimilarMovies(
            String movieId, int page, int size) {
        if (!recommendationRepository.movieExists(movieId)) {
            throw new ResourceNotFoundException("Film introuvable : " + movieId);
        }
        Pageable pageable = toPageable(page, size);
        Page<RecommendationRow> rows = recommendationRepository.findSimilarMovies(movieId, pageable);
        return PageResponse.from(rows.map(recommendationMapper::toItem));
    }

    private Pageable toPageable(int page, int size) {
        return PageRequest.of(
                Math.max(page, 0),
                size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE));
    }
}
