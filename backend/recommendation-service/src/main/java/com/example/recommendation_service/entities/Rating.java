package com.example.recommendation_service.entities;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

import lombok.Getter;
import lombok.Setter;

/**
 * Mapping OGM du nœud Rating : (:User)-[:GAVE_RATING]->(:Rating)-[:FOR_MOVIE]->(:Movie).
 */
@Node("Rating")
@Getter
@Setter
public class Rating {

    @Id
    private String id;
    private String userId;
    private String movieId;
    private Integer rating;
    private Instant createdAt;
    private Instant updatedAt;

    @Relationship(type = "FOR_MOVIE", direction = Relationship.Direction.OUTGOING)
    private Movie movie;
}
