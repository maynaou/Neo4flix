package com.example.recommendation_service.entities;

import org.springframework.data.annotation.Id;
import org.springframework.data.neo4j.core.schema.Node;

import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Node("Genre")
@Data
@NoArgsConstructor
@Builder
public class Genre {

    @Id
    private String name;

    public Genre(String name) {
        this.name = name;
    }
}
