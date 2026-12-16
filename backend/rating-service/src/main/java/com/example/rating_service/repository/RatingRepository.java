package com.example.rating_service.repository;

import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.stereotype.Repository;

import com.example.rating_service.models.Rating;

@Repository
public interface RatingRepository extends Neo4jRepository<Rating, String> {
}
