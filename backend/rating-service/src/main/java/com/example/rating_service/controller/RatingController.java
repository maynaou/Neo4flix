package com.example.rating_service.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.rating_service.dto.request.CreateUpdateRatingRequest;
import com.example.rating_service.dto.response.RatingResponse;
import com.example.rating_service.dto.response.ResponseMessage;
import com.example.rating_service.dto.response.UserMovieRatingResponse;
import com.example.rating_service.service.RatingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/rating")
public class RatingController {
    private final RatingService ratingService;

    public RatingController(RatingService ratingService) {
        this.ratingService = ratingService;
    }

    // Create or update the authenticated user's rating for a movie.
    @PutMapping("/rate")
    public RatingResponse upsertMovieRating(@Valid @RequestBody CreateUpdateRatingRequest request,
            Principal principal) {
        String userId = principal.getName();
        return ratingService.upsertMovieRating(request, userId);
    }

    // get all ratings for a specific movie.
    @GetMapping("/movie/{movieId}")
    public Double getMovieRatings(@PathVariable String movieId) {
        return ratingService.getMovieRatings(movieId);
    }

    // get all ratings made by the authenticated user.
    @GetMapping("/me")
    public List<UserMovieRatingResponse> getMyRatings(Principal principal) {
        String userId = principal.getName();
        return ratingService.getMyRatings(userId);
    }

    // get the authenticated user's rating for a specific movie.
    @GetMapping("/me/movie/{movieId}")
    public Integer getMyOwnRatingMovie(@PathVariable String movieId, Principal principal) {
        String userId = principal.getName();
        return ratingService.getMyOwnRatingForMovie(movieId, userId);
    }

    // Delete the authenticated user's rating for a specific movie.
    @DeleteMapping("/delete/{movieId}")
    public ResponseMessage deleteMovieRating(@PathVariable String movieId, Principal principal) {
        String userId = principal.getName();
        return ratingService.deleteMovieRating(movieId, userId);
    }
}
