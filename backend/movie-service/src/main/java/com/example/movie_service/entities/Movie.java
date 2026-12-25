package com.example.movie_service.entities;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;
import org.springframework.data.neo4j.core.support.UUIDStringGenerator;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Node("Movie")
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Movie {

    @Id
    @GeneratedValue(UUIDStringGenerator.class)
    private String id;

    private Long tmdbId;
    private String title;
    private Integer releaseYear;
    private String description;      // peut être null
    private Integer runtimeMinutes;  // durée en minutes, peut être null
    private String posterUrl;        // affiche (liste et détails)
    private String backdropUrl;      // grande image de fond (page détails)
    private String videoUrl;         // source vidéo (MP4/WEBM) pour le lecteur
    private String subtitleUrl;      // piste de sous-titres WebVTT (.vtt)

    @Version
    private Long version;

    @Builder.Default
    @Relationship(type = "HAS_GENRE", direction = Relationship.Direction.OUTGOING)
    private List<Genre> genres = new ArrayList<>();

    @Builder.Default
    @Relationship(type = "ACTED_IN", direction = Relationship.Direction.INCOMING)
    private List<Actor> actors = new ArrayList<>();
}