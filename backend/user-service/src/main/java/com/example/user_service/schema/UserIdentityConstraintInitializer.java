package com.example.user_service.schema;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class UserIdentityConstraintInitializer implements ApplicationRunner {

    private static final String DUPLICATE_USERNAMES_QUERY = """
            MATCH (user:User)
            WHERE user.username IS NOT NULL
            WITH user.username AS value, collect(user.id) AS ids
            WHERE size(ids) > 1
            RETURN value, ids
            ORDER BY value
            """;

    private static final String DUPLICATE_EMAILS_QUERY = """
            MATCH (user:User)
            WHERE user.email IS NOT NULL
            WITH user.email AS value, collect(user.id) AS ids
            WHERE size(ids) > 1
            RETURN value, ids
            ORDER BY value
            """;

    private static final String CREATE_USERNAME_CONSTRAINT = """
            CREATE CONSTRAINT user_username_unique IF NOT EXISTS
            FOR (user:User)
            REQUIRE user.username IS UNIQUE
            """;

    private static final String CREATE_EMAIL_CONSTRAINT = """
            CREATE CONSTRAINT user_email_unique IF NOT EXISTS
            FOR (user:User)
            REQUIRE user.email IS UNIQUE
            """;

    private final Neo4jClient neo4jClient;

    public UserIdentityConstraintInitializer(Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
    }

    @Override
    public void run(ApplicationArguments args) {
        initialize();
    }

    void initialize() {
        List<String> duplicateGroups = new ArrayList<>();
        duplicateGroups.addAll(describeDuplicates("username", DUPLICATE_USERNAMES_QUERY));
        duplicateGroups.addAll(describeDuplicates("email", DUPLICATE_EMAILS_QUERY));

        if (!duplicateGroups.isEmpty()) {
            throw new IllegalStateException(
                    "Cannot create unique constraints for :User until duplicate identities are resolved: "
                            + String.join("; ", duplicateGroups));
        }

        neo4jClient.query(CREATE_USERNAME_CONSTRAINT).run();
        neo4jClient.query(CREATE_EMAIL_CONSTRAINT).run();
    }

    private List<String> describeDuplicates(String field, String query) {
        return neo4jClient.query(query)
                .fetch()
                .all()
                .stream()
                .map(group -> "%s '%s' (ids=%s)".formatted(field, group.get("value"), group.get("ids")))
                .toList();
    }
}
