package com.example.movie_service.seed;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

/**
 * Attribue en profil dev une vidéo et des sous-titres de démonstration aux
 * films qui n'en ont pas encore. Les vidéos sont des courts métrages libres
 * (Blender Foundation, licences Creative Commons) hébergées publiquement,
 * et les sous-titres WebVTT sont servis par le frontend dans
 * public/assets/subtitles/.
 */
@Component
@Profile("dev")
@Order(5)
public class FreeMediaSeeder implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(FreeMediaSeeder.class);

    private record DemoMedia(String videoUrl, String subtitleUrl) {}

    private static final List<DemoMedia> DEMO_MEDIA = List.of(
            new DemoMedia(
                    "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                    "/assets/subtitles/big-buck-bunny.vtt"),
            new DemoMedia(
                    "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
                    "/assets/subtitles/elephants-dream.vtt"),
            new DemoMedia(
                    "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
                    "/assets/subtitles/sintel.vtt"),
            new DemoMedia(
                    "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
                    "/assets/subtitles/tears-of-steel.vtt"));

    private final Neo4jClient neo4j;

    public FreeMediaSeeder(Neo4jClient neo4j) {
        this.neo4j = neo4j;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<String> movieIds = neo4j.query("""
                MATCH (m:Movie)
                WHERE m.videoUrl IS NULL OR m.videoUrl = ''
                RETURN m.id AS id
                ORDER BY m.title, m.id
                """)
                .fetchAs(String.class)
                .mappedBy((typeSystem, record) -> record.get("id").asString())
                .all().stream().toList();

        if (movieIds.isEmpty()) {
            return;
        }

        for (int index = 0; index < movieIds.size(); index++) {
            DemoMedia media = DEMO_MEDIA.get(index % DEMO_MEDIA.size());
            neo4j.query("""
                    MATCH (m:Movie {id: $movieId})
                    SET m.videoUrl = $videoUrl,
                        m.subtitleUrl = coalesce(m.subtitleUrl, $subtitleUrl)
                    """)
                    .bind(movieIds.get(index)).to("movieId")
                    .bind(media.videoUrl()).to("videoUrl")
                    .bind(media.subtitleUrl()).to("subtitleUrl")
                    .run();
        }
        LOGGER.info("Médias de démonstration (vidéo libre + sous-titres) ajoutés à {} films.", movieIds.size());
    }
}
