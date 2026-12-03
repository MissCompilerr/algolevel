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
        assertThat(result.migrationsExecuted).isEqualTo(7);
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

    @Test
    void seededWorldsExistAndPublishedVersionConstraintsHold() throws SQLException {
        UUID worldId = UUID.fromString("01930000-0010-7000-8000-000000000001");
        UUID algoId = UUID.randomUUID();
        UUID v1Id = UUID.randomUUID();
        UUID v2Id = UUID.randomUUID();

        try (Connection conn = openConnection()) {
            try (Statement stmt = conn.createStatement();
                    ResultSet rs =
                            stmt.executeQuery("SELECT slug FROM worlds ORDER BY sort_order")) {
                List<String> worlds = new ArrayList<>();
                while (rs.next()) {
                    worlds.add(rs.getString("slug"));
                }
                assertThat(worlds).containsExactly("dsa", "daa");
            }

            try (PreparedStatement insertAlgo =
                    conn.prepareStatement(
                            "INSERT INTO algorithms (id, world_id, slug, category, difficulty)"
                                    + " VALUES (?, ?, ?, ?, ?)")) {
                insertAlgo.setObject(1, algoId);
                insertAlgo.setObject(2, worldId);
                insertAlgo.setString(3, "test-algo-constraint");
                insertAlgo.setString(4, "searching");
                insertAlgo.setString(5, "beginner");
                insertAlgo.executeUpdate();
            }

            try (PreparedStatement insertVer =
                    conn.prepareStatement(
                            "INSERT INTO algorithm_versions (id, algorithm_id, version_number,"
                                + " title, content_hash, status, body) VALUES (?, ?, ?, ?, ?, ?,"
                                + " '{}'::jsonb)")) {
                insertVer.setObject(1, v1Id);
                insertVer.setObject(2, algoId);
                insertVer.setInt(3, 1);
                insertVer.setString(4, "Test Algo v1");
                insertVer.setString(5, "hash1");
                insertVer.setString(6, "published");
                insertVer.executeUpdate();

                insertVer.setObject(1, v2Id);
                insertVer.setObject(2, algoId);
                insertVer.setInt(3, 2);
                insertVer.setString(4, "Test Algo v2");
                insertVer.setString(5, "hash2");
                insertVer.setString(6, "published");
                assertThatThrownBy(insertVer::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .satisfies(
                                ex ->
                                        assertThat(((SQLException) ex).getSQLState())
                                                .isEqualTo("23505"));
            }

            try (PreparedStatement updateBody =
                    conn.prepareStatement(
                            "UPDATE algorithm_versions SET body = '{\"mutated\":true}'::jsonb"
                                    + " WHERE id = ?")) {
                updateBody.setObject(1, v1Id);
                assertThatThrownBy(updateBody::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .hasMessageContaining("immutable");
            }

            try (PreparedStatement archive =
                    conn.prepareStatement(
                            "UPDATE algorithm_versions SET status = 'archived' WHERE id = ?")) {
                archive.setObject(1, v1Id);
                assertThat(archive.executeUpdate()).isEqualTo(1);
            }
        }
    }
}
