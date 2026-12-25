package com.example.movie_service.seed;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

@Component
@Profile("export")
@Order(4)
public class MovieSnapshotExporter implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(MovieSnapshotExporter.class);

    private final Neo4jClient neo4j;
    private final ObjectMapper objectMapper;
    private final Path target;

    public MovieSnapshotExporter(Neo4jClient neo4j, ObjectMapper objectMapper,
            @Value("${seed.export-path:src/main/resources/seed/movies.json}") String path) {
        this.neo4j = neo4j;
        this.objectMapper = objectMapper;
        this.target = Path.of(path);
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        Collection<Map<String, Object>> movies = neo4j.query("""
                MATCH (m:Movie) WHERE m.tmdbId IS NOT NULL
                RETURN m.tmdbId AS tmdbId,
                       m.title AS title,
                       m.releaseYear AS releaseYear,
                       m.description AS description,
                       m.runtimeMinutes AS runtimeMinutes,
                       m.posterUrl AS posterUrl,
                       m.backdropUrl AS backdropUrl,
                       m.videoUrl AS videoUrl,
                       m.subtitleUrl AS subtitleUrl,
                       [(m)-[:HAS_GENRE]->(g:Genre) | g.name] AS genres,
                       [(m)<-[:ACTED_IN]-(a:Actor) | a.name] AS actors
                ORDER BY m.tmdbId
                """).fetch().all();

        Files.createDirectories(target.getParent());
        objectMapper.writerWithDefaultPrettyPrinter().writeValue(target.toFile(), movies);
        LOGGER.info("{} films exportés dans {}", movies.size(), target.toAbsolutePath());
    }
}