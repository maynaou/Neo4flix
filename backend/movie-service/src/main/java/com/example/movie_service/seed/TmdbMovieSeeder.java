package com.example.movie_service.seed;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.example.movie_service.config.TmdbKeysConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.MissingNode;

@Component
@Profile("dev")
@Order(2)
public class TmdbMovieSeeder implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(TmdbMovieSeeder.class);
    private static final String TMDB_API_URL = "https://api.themoviedb.org/3";
    private static final String IMAGE_URL = "https://image.tmdb.org/t/p/";
    private static final int PAGES = 5;
    private static final int MAX_ACTORS = 12;

    private final MovieImporter importer;
    private final TmdbKeysConfig token;

    public TmdbMovieSeeder(MovieImporter importer, TmdbKeysConfig token) {
        this.importer = importer;
        this.token = token;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (importer.catalogExists()) {
            LOGGER.info("Catalogue déjà présent dans Neo4j, import TMDB ignoré.");
            return;
        }
        if (token.readAccessToken().isBlank()) {
            LOGGER.warn("tmdb.read-access-token absent : import TMDB ignoré.");
            return;
        }

        try {
            RestClient tmdb = RestClient.builder()
                    .baseUrl(TMDB_API_URL)
                    .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token.readAccessToken())
                    .build();
            importer.save(fetchMovies(tmdb));
        } catch (Exception e) {
            LOGGER.error("Import TMDB impossible : {}", e.getMessage());
        }
    }

    private List<Map<String, Object>> fetchMovies(RestClient tmdb) {
        List<Map<String, Object>> movies = new ArrayList<>();

        for (int page = 1; page <= PAGES; page++) {
            JsonNode results = get(tmdb,
                    "/discover/movie?language=fr-FR&sort_by=vote_count.desc&page={page}", page)
                    .path("results");

            for (JsonNode result : results) {
                long id = result.path("id").asLong();
                if (id == 0) continue;

                JsonNode details = get(tmdb,
                        "/movie/{id}?language=fr-FR&append_to_response=credits", id);
                Map<String, Object> movie = toMovie(details, id);
                if (movie != null) movies.add(movie);
            }
        }
        return movies;
    }

    private JsonNode get(RestClient tmdb, String uri, Object... vars) {
        JsonNode body = tmdb.get().uri(uri, vars).retrieve().body(JsonNode.class);
        return body == null ? MissingNode.getInstance() : body;
    }

    private Map<String, Object> toMovie(JsonNode d, long tmdbId) {
        String title = text(d.path("title"));
        if (title == null) return null;                 // film sans titre : on l'ignore

        int runtime = d.path("runtime").asInt(0);

        Map<String, Object> movie = new HashMap<>();
        movie.put("tmdbId", tmdbId);
        movie.put("title", title);
        movie.put("releaseYear", year(text(d.path("release_date"))));
        movie.put("description", text(d.path("overview")));
        movie.put("runtimeMinutes", runtime > 0 ? runtime : null);
        movie.put("posterUrl", imageUrl(d.path("poster_path"), "w500"));
        movie.put("backdropUrl", imageUrl(d.path("backdrop_path"), "w1280"));
        movie.put("genres", names(d.path("genres"), Integer.MAX_VALUE));
        movie.put("actors", names(d.path("credits").path("cast"), MAX_ACTORS));
        return movie;
    }

    private String text(JsonNode node) {
        String value = node.asText("").trim();
        return value.isEmpty() ? null : value;
    }

    private Integer year(String date) {
        return (date == null || date.length() < 4) ? null : Integer.valueOf(date.substring(0, 4));
    }

    private String imageUrl(JsonNode path, String size) {
        String p = text(path);
        return p == null ? null : IMAGE_URL + size + p;
    }

    private List<String> names(JsonNode array, int limit) {
        return StreamSupport.stream(array.spliterator(), false)
                .map(n -> n.path("name").asText("").trim())
                .filter(name -> !name.isEmpty())
                .limit(limit)
                .toList();
    }
}