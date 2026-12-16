package com.example.rating_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RatingResponse {
    private String movieId;
    private String userId;
    private Integer rating;
    private Double averageRating;
    private Long ratingCount;
}
