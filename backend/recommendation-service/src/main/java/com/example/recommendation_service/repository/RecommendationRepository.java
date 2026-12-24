package com.example.recommendation_service.repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.neo4j.driver.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Repository;

import com.example.recommendation_service.dto.RecommendationRow;

/**
 * Requêtes Cypher de recommandation sur le graphe Neo4j partagé.
 *
 * Modèle de graphe utilisé :
 *   (:User {id})-[:GAVE_RATING]->(:Rating {rating})-[:FOR_MOVIE]->(:Movie)
 *   (:Movie)-[:HAS_GENRE]->(:Genre {name})
 *
 * Deux familles d'algorithme sont exprimées en Cypher :
 *   1. Content-based filtering : les genres des films bien notés par
 *      l'utilisateur servent à proposer des films des mêmes genres.
 *   2. Collaborative filtering : les utilisateurs qui ont aimé les mêmes films
 *      (note >= 4) que lui servent à proposer les films qu'ils ont aimés.
 * Un fallback (meilleures notes moyennes) évite une page vide si l'utilisateur
 * n'a encore noté aucun film.
 *
 * La pagination est déléguée à Spring Data (`Pageable` -> SKIP/LIMIT en Cypher
 * + requête count), comme dans user-service/WatchListRepository.
 *
 * Toutes les valeurs venant du client sont passées en paramètres ($userId,
 * $genre, $year, $skip, $limit) : aucune concaténation d'entrée utilisateur.
 */
@Repository
public class RecommendationRepository {

    private static final String CONTENT_BASED_BRANCH = """
            MATCH (:User {id: $userId})-[:GAVE_RATING]->(liked:Rating)-[:FOR_MOVIE]->(likedMovie:Movie)
            WHERE liked.rating >= 4
            MATCH (likedMovie)-[:HAS_GENRE]->(sharedGenre:Genre)<-[:HAS_GENRE]-(m:Movie)
            WHERE NOT EXISTS {
                    MATCH (:User {id: $userId})-[:GAVE_RATING]->(:Rating)-[:FOR_MOVIE]->(m)
                  }
              AND m.id <> likedMovie.id
              %s
            WITH m, collect(DISTINCT sharedGenre.name) AS matchedGenres, count(DISTINCT likedMovie) AS likeCount
            OPTIONAL MATCH (r:Rating)-[:FOR_MOVIE]->(m)
            WITH m, matchedGenres, likeCount, avg(r.rating) AS averageRating
            RETURN m.id AS movieId,
                   m.title AS title,
                   m.releaseYear AS releaseYear,
                   m.posterUrl AS posterUrl,
                   [(m)-[:HAS_GENRE]->(g:Genre) | g.name] AS genres,
                   coalesce(averageRating, 0.0) AS averageRating,
                   (toFloat(size(matchedGenres)) + toFloat(likeCount) * 0.5
                     + coalesce(averageRating, 0.0) * 0.25) AS score,
                   [g IN matchedGenres | 'Genres similaires : ' + g] AS reasons
            """;

    private static final String COLLABORATIVE_BRANCH = """
            MATCH (:User {id: $userId})-[:GAVE_RATING]->(mine:Rating)-[:FOR_MOVIE]->(shared:Movie)
            WHERE mine.rating >= 4
            MATCH (neighbor:User)-[:GAVE_RATING]->(their:Rating)-[:FOR_MOVIE]->(shared)
            WHERE neighbor.id <> $userId AND their.rating >= 4
            WITH neighbor, count(DISTINCT shared) AS commonLikes
            MATCH (neighbor)-[:GAVE_RATING]->(rec:Rating)-[:FOR_MOVIE]->(m:Movie)
            WHERE rec.rating >= 4
              AND NOT EXISTS {
                    MATCH (:User {id: $userId})-[:GAVE_RATING]->(:Rating)-[:FOR_MOVIE]->(m)
                  }
              %s
            WITH m, sum(commonLikes) AS affinity, count(DISTINCT neighbor) AS neighborCount
            OPTIONAL MATCH (avgRating:Rating)-[:FOR_MOVIE]->(m)
            WITH m, affinity, neighborCount, avg(avgRating.rating) AS averageRating
            RETURN m.id AS movieId,
                   m.title AS title,
                   m.releaseYear AS releaseYear,
                   m.posterUrl AS posterUrl,
                   [(m)-[:HAS_GENRE]->(g:Genre) | g.name] AS genres,
                   coalesce(averageRating, 0.0) AS averageRating,
                   (toFloat(affinity) * 0.2 + toFloat(neighborCount)
                     + coalesce(averageRating, 0.0) * 0.25) AS score,
                   ['Les utilisateurs qui partagent vos goûts ont aimé ce film'] AS reasons
            """;

    private static final String COUNT_BRANCHES = """
            CALL {
                MATCH (:User {id: $userId})-[:GAVE_RATING]->(liked:Rating)-[:FOR_MOVIE]->(likedMovie:Movie)
                WHERE liked.rating >= 4
                MATCH (likedMovie)-[:HAS_GENRE]->(sharedGenre:Genre)<-[:HAS_GENRE]-(m:Movie)
                WHERE NOT EXISTS {
                        MATCH (:User {id: $userId})-[:GAVE_RATING]->(:Rating)-[:FOR_MOVIE]->(m)
                      }
                  AND m.id <> likedMovie.id
                  %s
                RETURN DISTINCT m.id AS movieId
                UNION ALL
                MATCH (:User {id: $userId})-[:GAVE_RATING]->(mine:Rating)-[:FOR_MOVIE]->(shared:Movie)
                WHERE mine.rating >= 4
                MATCH (neighbor:User)-[:GAVE_RATING]->(their:Rating)-[:FOR_MOVIE]->(shared)
                WHERE neighbor.id <> $userId AND their.rating >= 4
                MATCH (neighbor)-[:GAVE_RATING]->(rec:Rating)-[:FOR_MOVIE]->(m:Movie)
                WHERE rec.rating >= 4
                  AND NOT EXISTS {
                        MATCH (:User {id: $userId})-[:GAVE_RATING]->(:Rating)-[:FOR_MOVIE]->(m)
                      }
                  %s
                RETURN DISTINCT m.id AS movieId
            }
            RETURN count(DISTINCT movieId) AS total
            """;

    private final Neo4jClient neo4jClient;

    public RecommendationRepository(Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
    }

    /**
     * Recommandations fusionnées (content-based + collaborative), paginées.
     * Si aucune recommandation personnalisée n'existe, bascule sur le fallback
     * des films les mieux notés.
     */
    public Page<RecommendationRow> findRecommendations(
            String userId, String genre, Integer year, Pageable pageable) {
        long total = countRecommendations(userId, genre, year);
        if (total == 0) {
            return findTopRatedFallback(userId, genre, year, pageable);
        }

        String filters = filterClause(genre, year);
        String query = """
                CALL {
                    %s
                    UNION ALL
                    %s
                }
                WITH movieId, title, releaseYear, posterUrl, genres, averageRating,
                     sum(score) AS score, collect(reasons) AS reasonLists
                UNWIND reasonLists AS reasonList
                UNWIND reasonList AS reason
                WITH movieId, title, releaseYear, posterUrl, genres, averageRating, score,
                     collect(DISTINCT reason) AS reasons
                RETURN movieId AS id,
                       title AS title,
                       releaseYear AS releaseYear,
                       posterUrl AS posterUrl,
                       genres AS genres,
                       averageRating AS averageRating,
                       score AS score,
                       reasons AS reasons
                ORDER BY score DESC, title ASC
                SKIP $skip
                LIMIT $limit
                """.formatted(
                CONTENT_BASED_BRANCH.formatted(filters),
                COLLABORATIVE_BRANCH.formatted(filters));

        Map<String, Object> params = filterParams(genre, year);
        params.put("userId", userId);
        params.put("skip", pageable.getOffset());
        params.put("limit", (long) pageable.getPageSize());

        List<RecommendationRow> rows = neo4jClient.query(query)
                .bindAll(params)
                .fetchAs(RecommendationRow.class)
                .mappedBy((typeSystem, record) -> mapRow(record))
                .all().stream().toList();

        return new PageImpl<>(rows, pageable, total);
    }

    /**
     * Fallback : si l'utilisateur n'a aucune note (ou aucun genre en commun),
     * proposer les films les mieux notés par la communauté.
     */
    public Page<RecommendationRow> findTopRatedFallback(
            String userId, String genre, Integer year, Pageable pageable) {
        String filters = filterClause(genre, year);

        String query = """
                MATCH (m:Movie)
                WHERE NOT EXISTS {
                        MATCH (:User {id: $userId})-[:GAVE_RATING]->(:Rating)-[:FOR_MOVIE]->(m)
                      }
                  %s
                OPTIONAL MATCH (r:Rating)-[:FOR_MOVIE]->(m)
                WITH m, avg(r.rating) AS averageRating, count(r) AS ratingCount
                WHERE ratingCount > 0
                RETURN m.id AS id,
                       m.title AS title,
                       m.releaseYear AS releaseYear,
                       m.posterUrl AS posterUrl,
                       [(m)-[:HAS_GENRE]->(g:Genre) | g.name] AS genres,
                       coalesce(averageRating, 0.0) AS averageRating,
                       (coalesce(averageRating, 0.0) + toFloat(ratingCount) * 0.01) AS score,
                       ['Parmi les films les mieux notés de la communauté'] AS reasons
                ORDER BY score DESC, m.title ASC
                SKIP $skip
                LIMIT $limit
                """.formatted(filters);

        Map<String, Object> params = filterParams(genre, year);
        params.put("userId", userId);
        params.put("skip", pageable.getOffset());
        params.put("limit", (long) pageable.getPageSize());

        List<RecommendationRow> rows = neo4jClient.query(query)
                .bindAll(params)
                .fetchAs(RecommendationRow.class)
                .mappedBy((typeSystem, record) -> mapRow(record))
                .all().stream().toList();

        return new PageImpl<>(rows, pageable, countTopRatedFallback(userId, genre, year));
    }

    /**
     * Films similaires à un film donné : même genre, pondérés par la note
     * moyenne (utile pour "related movies" / partage), paginés.
     */
    public Page<RecommendationRow> findSimilarMovies(String movieId, Pageable pageable) {
        String query = """
                MATCH (source:Movie {id: $movieId})-[:HAS_GENRE]->(g:Genre)<-[:HAS_GENRE]-(m:Movie)
                WHERE m.id <> $movieId
                WITH m, collect(DISTINCT g.name) AS sharedGenres
                OPTIONAL MATCH (r:Rating)-[:FOR_MOVIE]->(m)
                WITH m, sharedGenres, avg(r.rating) AS averageRating
                RETURN m.id AS id,
                       m.title AS title,
                       m.releaseYear AS releaseYear,
                       m.posterUrl AS posterUrl,
                       [(m)-[:HAS_GENRE]->(x:Genre) | x.name] AS genres,
                       coalesce(averageRating, 0.0) AS averageRating,
                       toFloat(size(sharedGenres)) + coalesce(averageRating, 0.0) * 0.25 AS score,
                       [g IN sharedGenres | 'Genre commun : ' + g] AS reasons
                ORDER BY score DESC, m.title ASC
                SKIP $skip
                LIMIT $limit
                """;

        List<RecommendationRow> rows = neo4jClient.query(query)
                .bind(movieId).to("movieId")
                .bind(pageable.getOffset()).to("skip")
                .bind((long) pageable.getPageSize()).to("limit")
                .fetchAs(RecommendationRow.class)
                .mappedBy((typeSystem, record) -> mapRow(record))
                .all().stream().toList();

        return new PageImpl<>(rows, pageable, countSimilarMovies(movieId));
    }

    public boolean movieExists(String movieId) {
        return neo4jClient.query("MATCH (m:Movie {id: $movieId}) RETURN count(m) AS count")
                .bind(movieId).to("movieId")
                .fetchAs(Long.class)
                .mappedBy((typeSystem, record) -> record.get("count").asLong())
                .one()
                .orElse(0L) > 0;
    }

    private long countRecommendations(String userId, String genre, Integer year) {
        String filters = filterClause(genre, year);
        String query = COUNT_BRANCHES.formatted(filters, filters);

        Map<String, Object> params = filterParams(genre, year);
        params.put("userId", userId);

        return neo4jClient.query(query)
                .bindAll(params)
                .fetchAs(Long.class)
                .mappedBy((typeSystem, record) -> record.get("total").asLong())
                .one()
                .orElse(0L);
    }

    private long countTopRatedFallback(String userId, String genre, Integer year) {
        String query = """
                MATCH (m:Movie)
                WHERE NOT EXISTS {
                        MATCH (:User {id: $userId})-[:GAVE_RATING]->(:Rating)-[:FOR_MOVIE]->(m)
                      }
                  %s
                OPTIONAL MATCH (r:Rating)-[:FOR_MOVIE]->(m)
                WITH m, count(r) AS ratingCount
                WHERE ratingCount > 0
                RETURN count(m) AS total
                """.formatted(filterClause(genre, year));

        Map<String, Object> params = filterParams(genre, year);
        params.put("userId", userId);

        return neo4jClient.query(query)
                .bindAll(params)
                .fetchAs(Long.class)
                .mappedBy((typeSystem, record) -> record.get("total").asLong())
                .one()
                .orElse(0L);
    }

    private long countSimilarMovies(String movieId) {
        return neo4jClient.query("""
                MATCH (source:Movie {id: $movieId})-[:HAS_GENRE]->(g:Genre)<-[:HAS_GENRE]-(m:Movie)
                WHERE m.id <> $movieId
                RETURN count(DISTINCT m) AS total
                """)
                .bind(movieId).to("movieId")
                .fetchAs(Long.class)
                .mappedBy((typeSystem, record) -> record.get("total").asLong())
                .one()
                .orElse(0L);
    }

    private String filterClause(String genre, Integer year) {
        StringBuilder clause = new StringBuilder();
        if (genre != null && !genre.isBlank()) {
            clause.append("AND EXISTS { MATCH (m)-[:HAS_GENRE]->(fg:Genre) WHERE toLower(fg.name) = toLower($genre) }");
        }
        if (year != null) {
            clause.append("\nAND m.releaseYear = $year");
        }
        return clause.toString();
    }

    private Map<String, Object> filterParams(String genre, Integer year) {
        Map<String, Object> params = new HashMap<>();
        if (genre != null && !genre.isBlank()) {
            params.put("genre", genre.trim());
        }
        if (year != null) {
            params.put("year", year);
        }
        return params;
    }

    private RecommendationRow mapRow(org.neo4j.driver.Record record) {
        return new RecommendationRow(
                record.get("id").asString(),
                record.get("title").asString(),
                record.get("releaseYear").isNull() ? null : record.get("releaseYear").asInt(),
                record.get("posterUrl").isNull() ? null : record.get("posterUrl").asString(),
                record.get("genres").asList(Value::asString),
                record.get("averageRating").isNull() ? 0.0 : record.get("averageRating").asDouble(),
                record.get("score").isNull() ? 0.0 : record.get("score").asDouble(),
                record.get("reasons").asList(Value::asString));
    }
}
