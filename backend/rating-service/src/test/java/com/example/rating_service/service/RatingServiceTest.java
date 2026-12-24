package com.example.rating_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.rating_service.dto.request.CreateUpdateRatingRequest;
import com.example.rating_service.dto.response.UserMovieRatingResponse;
import com.example.rating_service.exception.GlobalException;
import com.example.rating_service.repository.RatingRepository;

@ExtendWith(MockitoExtension.class)
class RatingServiceTest {

    @Mock
    private RatingRepository ratingRepository;
    @InjectMocks
    private RatingService ratingService;

    @Test
    void upsertRatingReturnsAverageAndCount() {
        CreateUpdateRatingRequest request = new CreateUpdateRatingRequest();
        request.setMovieId("movie-1");
        request.setRating(4);
        when(ratingRepository.findAllRatingsByMovieId("movie-1"))
                .thenReturn(java.util.Arrays.asList(4, 2, null, 5));

        var response = ratingService.upsertMovieRating(request, "user-1");

        verify(ratingRepository).upsertMovieRating("movie-1", "user-1", 4);
        assertEquals(4, response.getRating());
        assertEquals(11.0 / 3.0, response.getAverageRating());
        assertEquals(3L, response.getRatingCount());
    }

    @Test
    void getMovieRatingsReturnsZeroForEmptyOrNullRatings() {
        when(ratingRepository.findAllRatingsByMovieId("empty")).thenReturn(List.of());
        assertEquals(0.0, ratingService.getMovieRatings("empty"));

        when(ratingRepository.findAllRatingsByMovieId("null-only"))
                .thenReturn(java.util.Arrays.asList(null, null));
        assertEquals(0.0, ratingService.getMovieRatings("null-only"));
    }

    @Test
    void getMyRatingsDelegatesToRepository() {
        List<UserMovieRatingResponse> ratings = List.of(
                new UserMovieRatingResponse("movie-1", 5, 4.5, 2L));
        when(ratingRepository.findRatingsByUserId("user-1")).thenReturn(ratings);

        assertEquals(ratings, ratingService.getMyRatings("user-1"));
    }

    @Test
    void getMyOwnRatingThrowsWhenMissing() {
        when(ratingRepository.findRatingByMovieIdAndUserId("movie-1", "user-1"))
                .thenReturn(Optional.empty());

        assertThrows(GlobalException.class,
                () -> ratingService.getMyOwnRatingForMovie("movie-1", "user-1"));
    }

    @Test
    void deleteRatingDeletesExistingRating() {
        when(ratingRepository.findRatingByMovieIdAndUserId("movie-1", "user-1"))
                .thenReturn(Optional.of(5));

        var response = ratingService.deleteMovieRating("movie-1", "user-1");

        verify(ratingRepository).deleteMovieRating("movie-1", "user-1");
        assertEquals("rating deleted successfully", response.getMessage());
    }
}
