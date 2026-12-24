package com.example.recommendation_service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.example.recommendation_service.dto.PageResponse;
import com.example.recommendation_service.dto.RecommendationItem;
import com.example.recommendation_service.dto.RecommendationRow;
import com.example.recommendation_service.exception.ResourceNotFoundException;
import com.example.recommendation_service.mappers.RecommendationMapper;
import com.example.recommendation_service.repository.RecommendationRepository;
import com.example.recommendation_service.services.RecommendationService;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    @Mock
    private RecommendationRepository recommendationRepository;

    @Mock
    private RecommendationMapper recommendationMapper;

    @InjectMocks
    private RecommendationService recommendationService;

    @Test
    void getRecommendationsMapsRowsAndReturnsPaginationMetadata() {
        RecommendationRow row = row("movie-1");
        RecommendationRow row2 = row("movie-2");
        RecommendationRow row3 = row("movie-3");
        RecommendationItem item = item("movie-1");
        RecommendationItem item2 = item("movie-2");
        RecommendationItem item3 = item("movie-3");
        var rows = new PageImpl<>(List.of(row, row2, row3), PageRequest.of(1, 5), 8);
        when(recommendationRepository.findRecommendations("user-1", "Drama", 2020, PageRequest.of(1, 5)))
                .thenReturn(rows);
        when(recommendationMapper.toItem(row)).thenReturn(item);
        when(recommendationMapper.toItem(row2)).thenReturn(item2);
        when(recommendationMapper.toItem(row3)).thenReturn(item3);

        PageResponse<RecommendationItem> result =
                recommendationService.getRecommendations("user-1", "Drama", 2020, 1, 5);

        assertThat(result.content()).containsExactly(item, item2, item3);
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(5);
        assertThat(result.totalElements()).isEqualTo(8);
        assertThat(result.totalPages()).isEqualTo(2);
        assertThat(result.last()).isTrue();
        verify(recommendationRepository).findRecommendations("user-1", "Drama", 2020, PageRequest.of(1, 5));
        verify(recommendationMapper).toItem(row);
        verify(recommendationMapper).toItem(row2);
        verify(recommendationMapper).toItem(row3);
    }

    @Test
    void getRecommendationsClampsPageAndSizeToSupportedValues() {
        var rows = new PageImpl<RecommendationRow>(List.of(), PageRequest.of(0, 100), 0);
        when(recommendationRepository.findRecommendations(eq("user-1"), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(rows);

        recommendationService.getRecommendations("user-1", null, null, -3, 500);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(recommendationRepository).findRecommendations(eq("user-1"), isNull(), isNull(), pageable.capture());
        assertThat(pageable.getValue()).isEqualTo(PageRequest.of(0, 100));
    }

    @Test
    void getRecommendationsUsesDefaultPageSizeWhenSizeIsNotPositive() {
        var rows = new PageImpl<RecommendationRow>(List.of(), PageRequest.of(0, 20), 0);
        when(recommendationRepository.findRecommendations(eq("user-1"), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(rows);

        recommendationService.getRecommendations("user-1", null, null, -1, 0);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(recommendationRepository).findRecommendations(eq("user-1"), isNull(), isNull(), pageable.capture());
        assertThat(pageable.getValue()).isEqualTo(PageRequest.of(0, 20));
    }

    @Test
    void getSimilarMoviesMapsRowsAndReturnsPaginationMetadata() {
        RecommendationRow row = row("movie-2");
        RecommendationItem item = item("movie-2");
        var rows = new PageImpl<>(List.of(row), PageRequest.of(0, 3), 1);
        when(recommendationRepository.movieExists("movie-1")).thenReturn(true);
        when(recommendationRepository.findSimilarMovies("movie-1", PageRequest.of(0, 3))).thenReturn(rows);
        when(recommendationMapper.toItem(row)).thenReturn(item);

        PageResponse<RecommendationItem> result = recommendationService.getSimilarMovies("movie-1", 0, 3);

        assertThat(result.content()).containsExactly(item);
        assertThat(result.totalElements()).isEqualTo(1);
        verify(recommendationRepository).movieExists("movie-1");
        verify(recommendationRepository).findSimilarMovies("movie-1", PageRequest.of(0, 3));
        verify(recommendationMapper).toItem(row);
    }

    @Test
    void getSimilarMoviesThrowsWhenMovieDoesNotExist() {
        when(recommendationRepository.movieExists("missing-movie")).thenReturn(false);

        assertThatThrownBy(() -> recommendationService.getSimilarMovies("missing-movie", 0, 20))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("missing-movie");

        verify(recommendationRepository, never()).findSimilarMovies(any(), any(Pageable.class));
    }

    private RecommendationRow row(String id) {
        return new RecommendationRow(id, "A film", 2020, "/poster.jpg", List.of("Drama"), 4.2, 8.5,
                List.of("Genres similaires : Drama"));
    }

    private RecommendationItem item(String id) {
        return new RecommendationItem(id, "A film", 2020, "/poster.jpg", List.of("Drama"), 4.2, 8.5,
                List.of("Genres similaires : Drama"));
    }
}
