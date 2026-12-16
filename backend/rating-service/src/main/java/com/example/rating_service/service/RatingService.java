package com.example.rating_service.service;

import com.example.rating_service.dto.request.CreateUpdateRatingRequest;
import com.example.rating_service.dto.response.RatingResponse;
import com.example.rating_service.dto.response.ResponseMessage;
import com.example.rating_service.exception.GlobalException;
import com.example.rating_service.models.Movie;
import com.example.rating_service.models.Rating;
import com.example.rating_service.repository.RatingRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class RatingService {
    private final RatingRepository ratingRepository;

    public RatingService(RatingRepository ratingRepository) {
        this.ratingRepository = ratingRepository;
    }

    public RatingResponse upsertMovieRating(CreateUpdateRatingRequest request, String userId) {
        Optional<Rating> existing = ratingRepository.findByMovieIdAndUserId(
                request.getMovieId(), userId);

        Rating rating;
        if (existing.isPresent()) {
            rating = existing.get();
            rating.setRating(request.getRating());
        } else {
            rating = new Rating();
            rating.setRating(request.getRating());

            Movie movie = new Movie();
            movie.setId(request.getMovieId());
            rating.setMovie(movie);
        }

        Rating saved = ratingRepository.save(rating);
        if (saved != null) {
            rating = saved;
        }

        List<Rating> movieRatings = ratingRepository.findAllByMovieId(request.getMovieId());
        return buildResponse(request.getMovieId(), userId, rating.getRating(),
                movieRatings == null ? List.of(rating) : movieRatings);
    }

    public Double getMovieRatings(String movieId) {
        List<Rating> ratings = ratingRepository.findAllByMovieId(movieId);

        if (ratings.isEmpty()) {
            return 0.0;
        }

        double sum = 0;
        int count = 0;

        for (Rating rating : ratings) {
            if (rating != null && rating.getRating() != null) {
                sum += rating.getRating();
                count++;
            }
        }

        return count == 0 ? 0.0 : sum / count;
    }

    public Integer getMyOwnRatingForMovie(String movieId, String userId) {
        Rating rating = ratingRepository.findByMovieIdAndUserId(movieId, userId)
                .orElseThrow(() -> new GlobalException(
                        "Rating not found for this movie", HttpStatus.NOT_FOUND));

        return rating.getRating();
    }

    public ResponseMessage deleteMovieRating(String movieId, String userId) {
        Rating rating = ratingRepository.findByMovieIdAndUserId(movieId, userId)
                .orElseThrow(() -> new GlobalException(
                        "Rating not found for this movie", HttpStatus.NOT_FOUND));
        ratingRepository.delete(rating);
        return new ResponseMessage("rating deleted successfully");
    }

    private RatingResponse buildResponse(String movieId, String userId, Integer ownRating,
            List<Rating> ratings) {
        double sum = 0;
        long count = 0;

        for (Rating rating : ratings) {
            if (rating != null && rating.getRating() != null) {
                sum += rating.getRating();
                count++;
            }
        }

        Double average = count == 0 ? 0.0 : sum / count;
        return new RatingResponse(movieId, userId, ownRating, average, count);
    }
}
