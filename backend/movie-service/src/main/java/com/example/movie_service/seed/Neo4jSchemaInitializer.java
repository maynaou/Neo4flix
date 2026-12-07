package com.example.movie_service.seed;

import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class Neo4jSchemaInitializer implements ApplicationRunner {

    private final Neo4jClient neo4j;

    public Neo4jSchemaInitializer(Neo4jClient neo4j) {
        this.neo4j = neo4j;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (String statement : List.of(
                "CREATE CONSTRAINT movie_id_unique IF NOT EXISTS FOR (m:Movie) REQUIRE m.id IS UNIQUE",
                "CREATE CONSTRAINT movie_tmdb_id_unique IF NOT EXISTS FOR (m:Movie) REQUIRE m.tmdbId IS UNIQUE",
                "CREATE CONSTRAINT genre_name_unique IF NOT EXISTS FOR (g:Genre) REQUIRE g.name IS UNIQUE",
                "CREATE CONSTRAINT actor_name_unique IF NOT EXISTS FOR (a:Actor) REQUIRE a.name IS UNIQUE",
                "CREATE INDEX movie_release_year IF NOT EXISTS FOR (m:Movie) ON (m.releaseYear)")) {
            neo4j.query(statement).run();
        }
    }
}