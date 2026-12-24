package com.example.recommendation_service.repository;

import java.util.List;

import org.springframework.data.neo4j.repository.Neo4jRepository;

import com.example.recommendation_service.entities.Movie;

/**
 * Repository OGM Spring Data Neo4j : illustre l'utilisation des entités
 * mappées (@Node / @Relationship) pour les opérations simples de lecture.
 */
public interface MovieNodeRepository extends Neo4jRepository<Movie, String> {

    List<Movie> findByReleaseYear(Integer releaseYear);
}
