package com.example.rating_service.service;

import com.example.rating_service.dto.request.CreateRatingRequest;
import com.example.rating_service.dto.response.RatingResponse;
import com.example.rating_service.dto.response.ResponseMessage;
import com.example.rating_service.repository.RatingRepository;

public class RatingService {
    private final RatingRepository ratingRepository;

    public RatingService(RatingRepository ratingRepository) {
        this.ratingRepository = ratingRepository;
    }

    public RatingResponse upsertMovieRating(CreateRatingRequest request, String userId) {
        return null;
    }

    public RatingResponse getMovieRatings(String movieId, String userId) {
        return null;
    }

    public RatingResponse getMyOwnRatingForMovie(String movieId, String userId) {
        return null;
    }

    public ResponseMessage deleteMovieRating(String movieId, String userId) {
        return new ResponseMessage("rating deleted successfully");
    }

}
