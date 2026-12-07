package com.example.movie_service.repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.neo4j.driver.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Repository;

import com.example.movie_service.dto.MovieSummary;

@Repository
public class MovieSearchRepository {

    private final Neo4jClient neo4j;

    public MovieSearchRepository(Neo4jClient neo4j) {
        this.neo4j = neo4j;
    }

    public Page<MovieSummary> search(String title, String genre, Integer year, Pageable pageable) {
        List<String> conditions = new ArrayList<>();
        Map<String, Object> params = new HashMap<>();

        if (title != null) {
            conditions.add("toLower(m.title) CONTAINS $title");
            params.put("title", title.toLowerCase());
        }
        if (genre != null) {
            conditions.add("EXISTS { MATCH (m)-[:HAS_GENRE]->(g:Genre) WHERE toLower(g.name) = $genre }");
            params.put("genre", genre.toLowerCase());
        }
        if (year != null) {
            conditions.add("m.releaseYear = $year");
            params.put("year", year);
        }
        String where = conditions.isEmpty() ? "" : "WHERE " + String.join(" AND ", conditions);

        long total = neo4j.query("MATCH (m:Movie) " + where + " RETURN count(m)")
                .bindAll(params)
                .fetchAs(Long.class).one().orElse(0L);

        Map<String, Object> pageParams = new HashMap<>(params);
        pageParams.put("skip", pageable.getOffset());
        pageParams.put("limit", pageable.getPageSize());

        String query = """
                MATCH (m:Movie) %s
                RETURN m.id AS id,
                       m.title AS title,
                       m.releaseYear AS releaseYear,
                       m.posterUrl AS posterUrl,
                       [(m)-[:HAS_GENRE]->(g:Genre) | g.name] AS genres
                ORDER BY m.title, m.id
                SKIP $skip LIMIT $limit
                """.formatted(where);

        List<MovieSummary> content = new ArrayList<>(neo4j.query(query)
                .bindAll(pageParams)
                .fetchAs(MovieSummary.class)
                .mappedBy((typeSystem, record) -> new MovieSummary(
                        record.get("id").asString(),
                        record.get("title").asString(),
                        record.get("releaseYear").isNull() ? null : record.get("releaseYear").asInt(),
                        record.get("posterUrl").isNull() ? null : record.get("posterUrl").asString(),
                        record.get("genres").asList(Value::asString)))
                .all());

        return new PageImpl<>(content, pageable, total);
    }
}