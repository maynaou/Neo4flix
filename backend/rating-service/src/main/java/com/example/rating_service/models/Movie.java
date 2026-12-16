package com.example.rating_service.models;

import org.springframework.data.annotation.Id;
import org.springframework.data.neo4j.core.schema.Node;
import lombok.Getter;
import lombok.Setter;

@Node("Movie")
@Getter
@Setter
public class Movie {

    @Id
    private String id;
}