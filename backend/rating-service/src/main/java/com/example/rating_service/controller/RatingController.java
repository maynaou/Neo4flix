package com.example.rating_service.controller;

import java.security.Principal;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.rating_service.dto.request.CreateRatingRequest;
import com.example.rating_service.dto.response.RatingResponse;
import com.example.rating_service.dto.response.ResponseMessage;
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
    public RatingResponse upsertMovieRating(@Valid @RequestBody CreateRatingRequest request, Principal principal) {
        String userId = principal.getName();
        return ratingService.upsertMovieRating(request,userId);
    }

    // get all ratings for a specific movie.
    @GetMapping("/movie/{movieId}")
    public RatingResponse getMovieRatings(@PathVariable String movieId, Principal principal) {
        String userId = principal.getName();
        return ratingService.getMovieRatings(movieId, userId);
    }

    // get the authenticated user's rating for a specific movie.
    @GetMapping("/me/movie/{movieId}")
    public RatingResponse getMyOwnRatingMovie(@PathVariable String movieId, Principal principal) {
        String userId = principal.getName();
        return ratingService.getMyOwnRatingForMovie(movieId, userId);
    }

    // Delete the authenticated user's rating for a specific movie.
    @DeleteMapping("/delete/{movieId}")
    public ResponseMessage deleteMovieRating(@PathVariable Long movieId, Principal principal) {
        String userId = principal.getName();
        return ratingService.deleteMovieRating(userId, userId);
    }
}
