package com.example.movie_service.entities;

import org.springframework.data.annotation.Id;
import org.springframework.data.neo4j.core.schema.Node;

import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Node("Actor")
@Data
@NoArgsConstructor
@Builder
public class Actor {
    @Id
    private String name;

    public Actor(String name) {
        this.name = name;
    }
}
