package com.example.rating_service.repository;

import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.example.rating_service.models.Rating;
import java.util.List;
import java.util.Optional;

@Repository
public interface RatingRepository extends Neo4jRepository<Rating, String> {

    @Query("""
            MATCH (u:User)-[r:RATED]->(m:Movie)
            WHERE m.id = $movieId
            RETURN r
            """)
    List<Rating> findAllByMovieId(@Param("movieId") String movieId);

    @Query("""
            MATCH (u:User {id: $userId})-[r:RATED]->(m:Movie {id: $movieId})
            RETURN r
            """)
    Optional<Rating> findByMovieIdAndUserId(@Param("movieId") String movieId,
            @Param("userId") String userId);
}
