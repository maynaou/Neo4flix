package com.example.rating_service.models;

import java.time.Instant;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;
import org.springframework.data.neo4j.core.support.UUIDStringGenerator;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Node("Rating")
public class Rating {
    @Id
    @GeneratedValue(UUIDStringGenerator.class)
    private String id;

    private String userId;
    private String movieId;
    private Integer rating;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;

    @Relationship(type = "FOR_MOVIE", direction = Relationship.Direction.OUTGOING)
    private Movie movie;
}