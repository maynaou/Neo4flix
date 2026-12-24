package com.example.recommendation_service.entities;

import java.util.HashSet;
import java.util.Set;

import org.springframework.data.annotation.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Mapping OGM (Spring Data Neo4j) du nœud Movie partagé avec movie-service.
 * Les requêtes de recommandation complexes utilisent Cypher via Neo4jClient,
 * mais cette entité démontre l'usage de l'OGM Neo4j dans le microservice.
 */
@Node("Movie")
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Movie {

    @Id
    private String id;
    private String title;
    private Integer releaseYear;
    private String description;
    private Integer runtimeMinutes;
    private String posterUrl;
    private String backdropUrl;

    @Builder.Default
    @Relationship(type = "HAS_GENRE", direction = Relationship.Direction.OUTGOING)
    private Set<Genre> genres = new HashSet<>();
}
