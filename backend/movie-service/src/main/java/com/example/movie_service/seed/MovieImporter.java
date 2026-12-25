package com.example.movie_service.seed;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

@Component
public class MovieImporter {

    private static final Logger LOGGER = LoggerFactory.getLogger(MovieImporter.class);

    private final Neo4jClient neo4j;

    public MovieImporter(Neo4jClient neo4j) {
        this.neo4j = neo4j;
    }

    public boolean catalogExists() {
        return neo4j.query("MATCH (m:Movie) RETURN count(m)")
                .fetchAs(Long.class).one().orElse(0L) > 0;
    }

    public void save(List<Map<String, Object>> movies) {
        String query = """
                UNWIND $movies AS movieData
                MERGE (movie:Movie {tmdbId: movieData.tmdbId})
                ON CREATE SET movie.id = randomUUID(),
                              movie.version = 0
                SET movie.title = movieData.title,
                    movie.releaseYear = movieData.releaseYear,
                    movie.description = movieData.description,
                    movie.runtimeMinutes = movieData.runtimeMinutes,
                    movie.posterUrl = movieData.posterUrl,
                    movie.backdropUrl = movieData.backdropUrl,
                    movie.videoUrl = movieData.videoUrl,
                    movie.subtitleUrl = movieData.subtitleUrl
                FOREACH (genreName IN movieData.genres |
                    MERGE (genre:Genre {name: genreName})
                    MERGE (movie)-[:HAS_GENRE]->(genre)
                )
                FOREACH (actorName IN movieData.actors |
                    MERGE (actor:Actor {name: actorName})
                    MERGE (actor)-[:ACTED_IN]->(movie)
                )
                """;
        neo4j.query(query).bind(movies).to("movies").run();
        LOGGER.info("{} films importés dans Neo4j.", movies.size());
    }
}