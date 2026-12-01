package com.algolevel.common.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class FlywayMigrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("algolevel_test")
                    .withUsername("algolevel")
                    .withPassword("algolevel_test");

    @BeforeAll
    static void migrateFromScratch() {
        MigrateResult result =
                Flyway.configure()
                        .dataSource(
                                POSTGRES.getJdbcUrl(),
                                POSTGRES.getUsername(),
                                POSTGRES.getPassword())
                        .locations("classpath:db/migration")
                        .load()
                        .migrate();
        assertThat(result.migrationsExecuted).isEqualTo(4);
    }

    private Connection openConnection() throws SQLException {
        return DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    @Test
    void seededRolesExistAfterMigration() throws SQLException {
        try (Connection conn = openConnection();
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery("SELECT name FROM roles ORDER BY name")) {
            List<String> roles = new ArrayList<>();
            while (rs.next()) {
                roles.add(rs.getString("name"));
            }
            assertThat(roles).containsExactly("ADMIN", "CONTENT_EDITOR", "STUDENT");
        }
    }

    @Test
    void duplicateEmailCaseInsensitiveIsRejected() throws SQLException {
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        try (Connection conn = openConnection();
                PreparedStatement insert =
                        conn.prepareStatement(
                                "INSERT INTO users (id, email, username) VALUES (?, ?, ?)")) {
            insert.setObject(1, id1);
            insert.setString(2, "Alice@Example.com");
            insert.setString(3, "alice_one");
            insert.executeUpdate();

            insert.setObject(1, id2);
            insert.setString(2, "alice@example.com");
            insert.setString(3, "alice_two");
            assertThatThrownBy(insert::executeUpdate)
                    .isInstanceOf(SQLException.class)
                    .satisfies(
                            ex -> assertThat(((SQLException) ex).getSQLState()).isEqualTo("23505"));
        }
    }

    @Test
    void duplicateUsernameCaseInsensitiveIsRejected() throws SQLException {
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        try (Connection conn = openConnection();
                PreparedStatement insert =
                        conn.prepareStatement(
                                "INSERT INTO users (id, email, username) VALUES (?, ?, ?)")) {
            insert.setObject(1, id1);
            insert.setString(2, "bob1@example.com");
            insert.setString(3, "BobCoder");
            insert.executeUpdate();

            insert.setObject(1, id2);
            insert.setString(2, "bob2@example.com");
            insert.setString(3, "bobcoder");
            assertThatThrownBy(insert::executeUpdate)
                    .isInstanceOf(SQLException.class)
                    .satisfies(
                            ex -> assertThat(((SQLException) ex).getSQLState()).isEqualTo("23505"));
        }
    }

    @Test
    void duplicateRefreshTokenHashIsRejected() throws SQLException {
        UUID userId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        try (Connection conn = openConnection()) {
            try (PreparedStatement insertUser =
                    conn.prepareStatement(
                            "INSERT INTO users (id, email, username) VALUES (?, ?, ?)")) {
                insertUser.setObject(1, userId);
                insertUser.setString(2, "tokenuser@example.com");
                insertUser.setString(3, "tokenuser");
                insertUser.executeUpdate();
            }

            try (PreparedStatement insertToken =
                    conn.prepareStatement(
                            "INSERT INTO refresh_tokens (id, user_id, family_id, token_hash,"
                                    + " expires_at) VALUES (?, ?, ?, ?, NOW() + INTERVAL '7"
                                    + " days')")) {
                insertToken.setObject(1, UUID.randomUUID());
                insertToken.setObject(2, userId);
                insertToken.setObject(3, familyId);
                insertToken.setString(4, "sha256_duplicate_hash");
                insertToken.executeUpdate();

                insertToken.setObject(1, UUID.randomUUID());
                insertToken.setObject(2, userId);
                insertToken.setObject(3, familyId);
                insertToken.setString(4, "sha256_duplicate_hash");
                assertThatThrownBy(insertToken::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .satisfies(
                                ex ->
                                        assertThat(((SQLException) ex).getSQLState())
                                                .isEqualTo("23505"));
            }
        }
    }

    @Test
    void analyticsEventsRequiresUserOrAnonymousId() throws SQLException {
        try (Connection conn = openConnection();
                PreparedStatement insert =
                        conn.prepareStatement(
                                "INSERT INTO analytics_events (id, user_id, anonymous_id,"
                                        + " event_name) VALUES (?, NULL, NULL, ?)")) {
            insert.setObject(1, UUID.randomUUID());
            insert.setString(2, "page_view");
            assertThatThrownBy(insert::executeUpdate)
                    .isInstanceOf(SQLException.class)
                    .satisfies(
                            ex -> assertThat(((SQLException) ex).getSQLState()).isEqualTo("23514"));
        }
    }
}
