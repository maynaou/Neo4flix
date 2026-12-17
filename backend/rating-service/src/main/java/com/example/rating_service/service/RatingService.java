package com.example.rating_service.service;

import com.example.rating_service.dto.request.CreateUpdateRatingRequest;
import com.example.rating_service.dto.response.RatingResponse;
import com.example.rating_service.dto.response.ResponseMessage;
import com.example.rating_service.dto.response.UserMovieRatingResponse;
import com.example.rating_service.exception.GlobalException;
import com.example.rating_service.repository.RatingRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RatingService {
    private final RatingRepository ratingRepository;

    public RatingService(RatingRepository ratingRepository) {
        this.ratingRepository = ratingRepository;
    }

    public RatingResponse upsertMovieRating(CreateUpdateRatingRequest request, String userId) {
        ratingRepository.upsertMovieRating(request.getMovieId(), userId, request.getRating());
        List<Integer> movieRatings = ratingRepository.findAllRatingsByMovieId(request.getMovieId());
        return buildResponse(request.getMovieId(), userId, request.getRating(), movieRatings);
    }

    public Double getMovieRatings(String movieId) {
        List<Integer> ratings = ratingRepository.findAllRatingsByMovieId(movieId);

        if (ratings.isEmpty()) {
            return 0.0;
        }

        double sum = 0;
        int count = 0;

        for (Integer rating : ratings) {
            if (rating != null) {
                sum += rating;
                count++;
            }
        }

        return count == 0 ? 0.0 : sum / count;
    }

    public List<UserMovieRatingResponse> getMyRatings(String userId) {
        return ratingRepository.findRatingsByUserId(userId);
    }

    public Integer getMyOwnRatingForMovie(String movieId, String userId) {
        return ratingRepository.findRatingByMovieIdAndUserId(movieId, userId)
                .orElseThrow(() -> new GlobalException(
                        "Rating not found for this movie", HttpStatus.NOT_FOUND));
    }

    public ResponseMessage deleteMovieRating(String movieId, String userId) {
        ratingRepository.findRatingByMovieIdAndUserId(movieId, userId)
                .orElseThrow(() -> new GlobalException(
                        "Rating not found for this movie", HttpStatus.NOT_FOUND));
        ratingRepository.deleteMovieRating(movieId, userId);
        return new ResponseMessage("rating deleted successfully");
    }

    private RatingResponse buildResponse(String movieId, String userId, Integer ownRating,
            List<Integer> ratings) {
        double sum = 0;
        long count = 0;

        for (Integer rating : ratings) {
            if (rating != null) {
                sum += rating;
                count++;
            }
        }

        Double average = count == 0 ? 0.0 : sum / count;
        return new RatingResponse(movieId, userId, ownRating, average, count);
    }
}
