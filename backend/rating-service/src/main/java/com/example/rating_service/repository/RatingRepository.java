package com.example.rating_service.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Repository;

import com.example.rating_service.dto.response.UserMovieRatingResponse;

@Repository
public class RatingRepository {
    private final Neo4jClient neo4jClient;

    public RatingRepository(Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
    }

    public List<UserMovieRatingResponse> findRatingsByUserId(String userId) {
        return neo4jClient
                .query("""
                        MATCH (:User {id: $userId})-[:GAVE_RATING]->(r:Rating)-[:FOR_MOVIE]->(m:Movie)
                        OPTIONAL MATCH (other:Rating)-[:FOR_MOVIE]->(m)
                        WITH r, m,
                             coalesce(avg(toFloat(other.rating)), 0.0) AS averageRating,
                             count(other.rating) AS ratingCount
                        RETURN m.id AS movieId,
                               r.rating AS rating,
                               averageRating,
                               ratingCount
                        ORDER BY coalesce(r.updatedAt, r.createdAt) DESC
                        """)
                .bind(userId).to("userId")
                .fetchAs(UserMovieRatingResponse.class)
                .mappedBy((typeSystem, record) -> new UserMovieRatingResponse(
                        record.get("movieId").asString(),
                        record.get("rating").isNull() ? null : record.get("rating").asInt(),
                        record.get("averageRating").asDouble(),
                        record.get("ratingCount").asLong()))
                .all().stream().toList();
    }

    public List<Integer> findAllRatingsByMovieId(String movieId) {
        return neo4jClient
                .query("""
                        MATCH (r:Rating)-[:FOR_MOVIE]->(m:Movie {id: $movieId})
                        RETURN r.rating
                        """)
                .bind(movieId).to("movieId")
                .fetchAs(Integer.class)
                .all().stream().toList();
    }

    public Optional<Integer> findRatingByMovieIdAndUserId(String movieId, String userId) {
        return neo4jClient
                .query("""
                        MATCH (:User {id: $userId})-[:GAVE_RATING]->(r:Rating)-[:FOR_MOVIE]->(:Movie {id: $movieId})
                        RETURN r.rating
                        """)
                .bind(movieId).to("movieId")
                .bind(userId).to("userId")
                .fetchAs(Integer.class)
                .one();
    }

    public void upsertMovieRating(String movieId, String userId, Integer rating) {
        neo4jClient
                .query("""
                        MATCH (u:User {id: $userId}), (m:Movie {id: $movieId})
                        MERGE (r:Rating {userId: $userId, movieId: $movieId})
                        ON CREATE SET r.id = randomUUID(), r.createdAt = datetime()
                        SET r.rating = $rating, r.updatedAt = datetime()
                        MERGE (u)-[:GAVE_RATING]->(r)
                        MERGE (r)-[:FOR_MOVIE]->(m)
                        """)
                .bind(movieId).to("movieId")
                .bind(userId).to("userId")
                .bind(rating).to("rating")
                .run();
    }

    public void deleteMovieRating(String movieId, String userId) {
        neo4jClient
                .query("""
                        MATCH (:User {id: $userId})-[:GAVE_RATING]->(r:Rating {userId: $userId, movieId: $movieId})
                              -[:FOR_MOVIE]->(:Movie {id: $movieId})
                        DETACH DELETE r
                        """)
                .bind(movieId).to("movieId")
                .bind(userId).to("userId")
                .run();
    }

    public void migrateLegacyRatings() {
        neo4jClient
                .query("""
                        MATCH (u:User)-[legacy:RATED]->(m:Movie)
                        MERGE (r:Rating {userId: u.id, movieId: m.id})
                        ON CREATE SET r.id = randomUUID(),
                                      r.rating = legacy.rating,
                                      r.createdAt = coalesce(legacy.createdAt, datetime()),
                                      r.updatedAt = coalesce(legacy.updatedAt, legacy.createdAt, datetime())
                        MERGE (u)-[:GAVE_RATING]->(r)
                        MERGE (r)-[:FOR_MOVIE]->(m)
                        DELETE legacy
                        """)
                .run();
    }
}
