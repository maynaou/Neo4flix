package com.example.movie_service.seed;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
@Order(3)
public class MovieSnapshotLoader implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(MovieSnapshotLoader.class);

    private final MovieImporter importer;
    private final ObjectMapper objectMapper;

    public MovieSnapshotLoader(MovieImporter importer, ObjectMapper objectMapper) {
        this.importer = importer;
        this.objectMapper = objectMapper;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (importer.catalogExists()) {
            return;
        }

        ClassPathResource file = new ClassPathResource("seed/movies.json");
        if (!file.exists()) {
            LOGGER.warn("seed/movies.json introuvable : la base reste vide.");
            return;
        }

        try (InputStream in = file.getInputStream()) {
            List<Map<String, Object>> movies = objectMapper.readValue(in, new TypeReference<>() {});
            importer.save(movies);
            LOGGER.info("Catalogue chargé depuis seed/movies.json.");
        } catch (Exception e) {
            LOGGER.error("Chargement de movies.json impossible : {}", e.getMessage());
        }
    }
}