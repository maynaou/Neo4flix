package com.example.movie_service.mappers;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

import com.example.movie_service.dto.MovieRequest;
import com.example.movie_service.dto.MovieResponse;
import com.example.movie_service.entities.Actor;
import com.example.movie_service.entities.Genre;
import com.example.movie_service.entities.Movie;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface MovieMapper {

    // Entité → réponse : MapStruct copie les champs qui ont le même nom
    @Mapping(target = "genres", source = "genres", qualifiedByName = "genreNames")
    @Mapping(target = "actors", source = "actors", qualifiedByName = "actorNames")
    MovieResponse toResponse(Movie movie);

    // Requête → entité : les champs techniques sont gérés par Spring Data ou le seeder
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "tmdbId", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "title", expression = "java(request.title().trim())")
    @Mapping(target = "genres", source = "genres", qualifiedByName = "toGenres")
    @Mapping(target = "actors", source = "actors", qualifiedByName = "toActors")
    Movie toEntity(MovieRequest request);


    @Mapping(target = "id", ignore = true)
    @Mapping(target = "tmdbId", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "title", expression = "java(request.title().trim())")
    @Mapping(target = "genres", source = "genres", qualifiedByName = "toGenres")
    @Mapping(target = "actors", source = "actors", qualifiedByName = "toActors")
    void updateEntity(MovieRequest request, @MappingTarget Movie movie);

    // ---- Conversions personnalisées pour les listes ----

    @org.mapstruct.Named("genreNames")
    default List<String> genreNames(List<Genre> genres) {
        return genres == null ? List.of()
                : genres.stream().map(Genre::getName).sorted().toList();
    }

    @org.mapstruct.Named("actorNames")
    default List<String> actorNames(List<Actor> actors) {
        return actors == null ? List.of()
                : actors.stream().map(Actor::getName).sorted().toList();
    }

    @org.mapstruct.Named("toGenres")
    default List<Genre> toGenres(List<String> names) {
        return names == null ? List.of()
                : names.stream().map(String::trim).filter(n -> !n.isEmpty())
                        .distinct().map(Genre::new).toList();
    }

    @org.mapstruct.Named("toActors")
    default List<Actor> toActors(List<String> names) {
        return names == null ? List.of()
                : names.stream().map(String::trim).filter(n -> !n.isEmpty())
                        .distinct().map(Actor::new).toList();
    }
}