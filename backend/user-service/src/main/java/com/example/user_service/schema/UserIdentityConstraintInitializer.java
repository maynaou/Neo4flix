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
            WITH toLower(trim(user.email)) AS value, collect(user.id) AS ids
            WHERE size(ids) > 1
            RETURN value, ids
            ORDER BY value
            """;

    private static final String DUPLICATE_USER_IDS_QUERY = """
            MATCH (user:User)
            WHERE user.id IS NOT NULL
            WITH user.id AS value, collect(elementId(user)) AS ids
            WHERE size(ids) > 1
            RETURN value, ids
            ORDER BY value
            """;

    private static final String DUPLICATE_REFRESH_TOKENS_QUERY = """
            MATCH (refreshToken:RefreshToken)
            WHERE refreshToken.tokenHash IS NOT NULL
            WITH refreshToken.tokenHash AS tokenHash, collect(elementId(refreshToken)) AS ids
            WHERE size(ids) > 1
            RETURN '[redacted]' AS value, ids
            ORDER BY value
            """;

    private static final String DELETE_LEGACY_REFRESH_TOKENS = """
            MATCH (refreshToken:RefreshToken)
            WHERE refreshToken.token IS NOT NULL OR refreshToken.tokenHash IS NULL
            DETACH DELETE refreshToken
            """;

    private static final String NORMALIZE_USER_EMAILS = """
            MATCH (user:User)
            WHERE user.email IS NOT NULL
            SET user.email = toLower(trim(user.email))
            """;

    private static final String CREATE_USER_ID_CONSTRAINT = """
            CREATE CONSTRAINT user_id_unique IF NOT EXISTS
            FOR (user:User)
            REQUIRE user.id IS UNIQUE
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

    private static final String DROP_LEGACY_REFRESH_TOKEN_CONSTRAINT = """
            DROP CONSTRAINT refresh_token_unique IF EXISTS
            """;

    private static final String CREATE_REFRESH_TOKEN_CONSTRAINT = """
            CREATE CONSTRAINT refresh_token_hash_unique IF NOT EXISTS
            FOR (refreshToken:RefreshToken)
            REQUIRE refreshToken.tokenHash IS UNIQUE
            """;

    private static final String CREATE_REFRESH_TOKEN_USER_ID_INDEX = """
            CREATE INDEX refresh_token_user_id IF NOT EXISTS
            FOR (refreshToken:RefreshToken)
            ON (refreshToken.userId)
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
        neo4jClient.query(DELETE_LEGACY_REFRESH_TOKENS).run();

        List<String> duplicateGroups = new ArrayList<>();
        duplicateGroups.addAll(describeDuplicates("User.id", DUPLICATE_USER_IDS_QUERY));
        duplicateGroups.addAll(describeDuplicates("username", DUPLICATE_USERNAMES_QUERY));
        duplicateGroups.addAll(describeDuplicates("email", DUPLICATE_EMAILS_QUERY));
        duplicateGroups.addAll(describeDuplicates("RefreshToken.tokenHash", DUPLICATE_REFRESH_TOKENS_QUERY));

        if (!duplicateGroups.isEmpty()) {
            throw new IllegalStateException(
                    "Cannot create Neo4j identity constraints until duplicate values are resolved: "
                            + String.join("; ", duplicateGroups));
        }

        neo4jClient.query(NORMALIZE_USER_EMAILS).run();
        neo4jClient.query(CREATE_USER_ID_CONSTRAINT).run();
        neo4jClient.query(CREATE_USERNAME_CONSTRAINT).run();
        neo4jClient.query(CREATE_EMAIL_CONSTRAINT).run();
        neo4jClient.query(DROP_LEGACY_REFRESH_TOKEN_CONSTRAINT).run();
        neo4jClient.query(CREATE_REFRESH_TOKEN_CONSTRAINT).run();
        neo4jClient.query(CREATE_REFRESH_TOKEN_USER_ID_INDEX).run();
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
