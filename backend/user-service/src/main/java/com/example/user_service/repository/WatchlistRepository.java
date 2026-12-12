package com.example.user_service.repository;

import java.util.List;
import java.util.Optional;

import org.neo4j.driver.Value;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Repository;

import com.example.user_service.dto.WatchlistMovieResponse;

@Repository
@SuppressWarnings("null")
public class WatchlistRepository {

    private final Neo4jClient neo4jClient;

    public WatchlistRepository(Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
    }

    public boolean addMovie(String userId, String movieId) {
        return neo4jClient.query("""
                MATCH (user:User {id: $userId}), (movie:Movie {id: $movieId})
                MERGE (user)-[watchlist:WATCHLIST]->(movie)
                ON CREATE SET watchlist.addedAt = datetime()
                RETURN movie.id AS id
                """)
                .bind(userId).to("userId")
                .bind(movieId).to("movieId")
                .fetch()
                .one()
                .isPresent();
    }

    public void removeMovie(String userId, String movieId) {
        neo4jClient.query("""
                MATCH (user:User {id: $userId})-[watchlist:WATCHLIST]->(movie:Movie {id: $movieId})
                DELETE watchlist
                """)
                .bind(userId).to("userId")
                .bind(movieId).to("movieId")
                .run();
    }

    public List<String> findMovieIds(String userId) {
        return neo4jClient.query("""
                MATCH (user:User {id: $userId})-[watchlist:WATCHLIST]->(movie:Movie)
                RETURN movie.id AS id
                ORDER BY watchlist.addedAt DESC, movie.id ASC
                """)
                .bind(userId).to("userId")
                .fetchAs(String.class)
                .mappedBy((typeSystem, record) -> record.get("id").asString())
                .all()
                .stream()
                .toList();
    }

    public List<WatchlistMovieResponse> findMovies(String userId, long skip, int limit) {
        return neo4jClient.query("""
                MATCH (user:User {id: $userId})-[watchlist:WATCHLIST]->(movie:Movie)
                OPTIONAL MATCH (movie)-[:HAS_GENRE]->(genre:Genre)
                WITH movie, watchlist, collect(DISTINCT genre.name) AS genres
                ORDER BY watchlist.addedAt DESC, movie.id ASC
                RETURN movie.id AS id,
                       movie.title AS title,
                       movie.releaseYear AS releaseYear,
                       movie.posterUrl AS posterUrl,
                       genres AS genres
                SKIP $skip
                LIMIT $limit
                """)
                .bind(userId).to("userId")
                .bind(skip).to("skip")
                .bind((long) limit).to("limit")
                .fetchAs(WatchlistMovieResponse.class)
                .mappedBy((typeSystem, record) -> new WatchlistMovieResponse(
                        record.get("id").asString(),
                        record.get("title").asString(),
                        nullableInteger(record.get("releaseYear")),
                        nullableString(record.get("posterUrl")),
                        record.get("genres").asList(Value::asString)))
                .all()
                .stream()
                .toList();
    }

    public long countMovies(String userId) {
        Optional<Long> count = neo4jClient.query("""
                MATCH (user:User {id: $userId})-[watchlist:WATCHLIST]->(movie:Movie)
                RETURN count(DISTINCT movie) AS total
                """)
                .bind(userId).to("userId")
                .fetchAs(Long.class)
                .mappedBy((typeSystem, record) -> record.get("total").asLong())
                .one();
        return count.orElse(0L);
    }

    private Integer nullableInteger(Value value) {
        return value.isNull() ? null : value.asInt();
    }

    private String nullableString(Value value) {
        return value.isNull() ? null : value.asString();
    }
}
