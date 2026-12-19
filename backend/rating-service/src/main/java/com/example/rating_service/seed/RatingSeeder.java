package com.example.rating_service.seed;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

@Component
@Profile("dev")
public class RatingSeeder implements ApplicationRunner {

    private static final int DEMO_USER_COUNT = 10;
    private static final int MAX_WAIT_ATTEMPTS = 60;
    private static final long WAIT_INTERVAL_MS = 1000;

    private final Neo4jClient neo4jClient;

    public RatingSeeder(Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
    }

    @Override
    public void run(ApplicationArguments args) throws InterruptedException {
        if (!waitForSeedData()) {
            System.out.println("Demo ratings seeding skipped: demo users or movies were not found.");
            return;
        }

        seedRatings();
        System.out.println("Demo ratings seeding completed.");
    }

    private boolean waitForSeedData() throws InterruptedException {
        for (int attempt = 0; attempt < MAX_WAIT_ATTEMPTS; attempt++) {
            if (labelExists("User")
                    && labelExists("Movie")
                    && countDemoUsers() >= DEMO_USER_COUNT
                    && countMovies() > 0) {
                return true;
            }
            Thread.sleep(WAIT_INTERVAL_MS);
        }
        return false;
    }

    private boolean labelExists(String label) {
        return neo4jClient.query("""
                CALL db.labels() YIELD label
                WHERE label = $label
                RETURN count(*) AS count
                """)
                .bind(label).to("label")
                .fetchAs(Long.class)
                .mappedBy((typeSystem, record) -> record.get("count").asLong())
                .one()
                .orElse(0L) > 0;
    }

    private long countDemoUsers() {
        return neo4jClient.query("""
                MATCH (u:User)
                WHERE u.id STARTS WITH 'demo-user-'
                RETURN count(u) AS count
                """)
                .fetchAs(Long.class)
                .mappedBy((typeSystem, record) -> record.get("count").asLong())
                .one()
                .orElse(0L);
    }

    private long countMovies() {
        return neo4jClient.query("""
                MATCH (m:Movie)
                RETURN count(m) AS count
                """)
                .fetchAs(Long.class)
                .mappedBy((typeSystem, record) -> record.get("count").asLong())
                .one()
                .orElse(0L);
    }

    private void seedRatings() {
        neo4jClient.query("""
                MATCH (u:User)
                WHERE u.id STARTS WITH 'demo-user-'
                MATCH (m:Movie)
                MERGE (r:Rating {userId: u.id, movieId: m.id})
                ON CREATE SET r.id = randomUUID(),
                              r.rating = toInteger(1 + floor(rand() * 5)),
                              r.createdAt = datetime(),
                              r.updatedAt = datetime()
                MERGE (u)-[:GAVE_RATING]->(r)
                MERGE (r)-[:FOR_MOVIE]->(m)
                """)
                .run();
    }
}
