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
        assertThat(result.migrationsExecuted).isEqualTo(9);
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

    @Test
    void progressConstraintsAndGuestMergeWork() throws SQLException {
        UUID userId = UUID.randomUUID();
        UUID algoId = UUID.randomUUID();
        UUID verId = UUID.randomUUID();
        UUID levelId = UUID.randomUUID();
        UUID worldId;

        try (Connection conn = openConnection()) {
            try (PreparedStatement findWorld =
                            conn.prepareStatement("SELECT id FROM worlds WHERE slug = 'dsa'");
                    ResultSet rs = findWorld.executeQuery()) {
                assertThat(rs.next()).isTrue();
                worldId = (UUID) rs.getObject("id");
            }

            try (PreparedStatement insertUser =
                    conn.prepareStatement(
                            "INSERT INTO users (id, email, username) VALUES (?, ?, ?)")) {
                insertUser.setObject(1, userId);
                insertUser.setString(2, "progress@example.com");
                insertUser.setString(3, "progress_user");
                insertUser.executeUpdate();
            }

            try (PreparedStatement insertAlgo =
                    conn.prepareStatement(
                            "INSERT INTO algorithms (id, world_id, slug, category, difficulty)"
                                    + " VALUES (?, ?, 'p5-test-algo', 'Searching', 'beginner')")) {
                insertAlgo.setObject(1, algoId);
                insertAlgo.setObject(2, worldId);
                insertAlgo.executeUpdate();
            }

            try (PreparedStatement insertVer =
                    conn.prepareStatement(
                            "INSERT INTO algorithm_versions (id, algorithm_id, version_number,"
                                + " title, content_hash, status, body) VALUES (?, ?, 1, 'P5 Algo',"
                                + " 'p5hash', 'published', '{}'::jsonb)")) {
                insertVer.setObject(1, verId);
                insertVer.setObject(2, algoId);
                insertVer.executeUpdate();
            }

            try (PreparedStatement insertLevel =
                    conn.prepareStatement(
                            "INSERT INTO levels (id, world_id, algorithm_id, slug, title,"
                                + " sort_order) VALUES (?, ?, ?, 'p5-level', 'P5 Level', 99)")) {
                insertLevel.setObject(1, levelId);
                insertLevel.setObject(2, worldId);
                insertLevel.setObject(3, algoId);
                insertLevel.executeUpdate();
            }

            // stars must be between 0 and 3
            try (PreparedStatement badStars =
                    conn.prepareStatement(
                            "INSERT INTO user_level_progress (id, user_id, level_id,"
                                    + " algorithm_version_id, stars) VALUES (?, ?, ?, ?, 4)")) {
                badStars.setObject(1, UUID.randomUUID());
                badStars.setObject(2, userId);
                badStars.setObject(3, levelId);
                badStars.setObject(4, verId);
                assertThatThrownBy(badStars::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .satisfies(
                                ex ->
                                        assertThat(((SQLException) ex).getSQLState())
                                                .isEqualTo("23514"));
            }

            // Insert user progress (1 star, score 75) and guest progress (2 stars, score 90)
            try (PreparedStatement insUserProg =
                    conn.prepareStatement(
                            "INSERT INTO user_level_progress (id, user_id, level_id,"
                                + " algorithm_version_id, status, stars, best_score, concept_done)"
                                + " VALUES (?, ?, ?, ?, 'COMPLETED', 1, 75, TRUE)")) {
                insUserProg.setObject(1, UUID.randomUUID());
                insUserProg.setObject(2, userId);
                insUserProg.setObject(3, levelId);
                insUserProg.setObject(4, verId);
                insUserProg.executeUpdate();
            }

            try (PreparedStatement insGuestProg =
                    conn.prepareStatement(
                            "INSERT INTO user_level_progress (id, anonymous_id, level_id,"
                                + " algorithm_version_id, status, stars, best_score,"
                                + " visualize_done) VALUES (?, 'anon-merge-1', ?, ?, 'COMPLETED',"
                                + " 2, 90, TRUE)")) {
                insGuestProg.setObject(1, UUID.randomUUID());
                insGuestProg.setObject(2, levelId);
                insGuestProg.setObject(3, verId);
                insGuestProg.executeUpdate();
            }

            // One active attempt per user + algorithm enforced
            try (PreparedStatement insAttempt =
                    conn.prepareStatement(
                            "INSERT INTO quiz_attempts (id, user_id, algorithm_id,"
                                    + " algorithm_version_id, question_order, option_orders,"
                                    + " expires_at, total_questions, status) VALUES (?, ?, ?, ?,"
                                    + " '[]'::jsonb, '{}'::jsonb, NOW() + interval '20 minutes', 8,"
                                    + " 'ACTIVE')")) {
                insAttempt.setObject(1, UUID.randomUUID());
                insAttempt.setObject(2, userId);
                insAttempt.setObject(3, algoId);
                insAttempt.setObject(4, verId);
                insAttempt.executeUpdate();

                insAttempt.setObject(1, UUID.randomUUID());
                assertThatThrownBy(insAttempt::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .satisfies(
                                ex ->
                                        assertThat(((SQLException) ex).getSQLState())
                                                .isEqualTo("23505"));
            }

            // Merge guest progress -> keeps better stars (2), score (90), and OR-ed flags
            try (PreparedStatement merge =
                    conn.prepareStatement("SELECT merge_guest_progress('anon-merge-1', ?)"); ) {
                merge.setObject(1, userId);
                try (ResultSet rs = merge.executeQuery()) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).isEqualTo(1);
                }
            }

            try (PreparedStatement check =
                    conn.prepareStatement(
                            "SELECT stars, best_score, concept_done, visualize_done FROM"
                                    + " user_level_progress WHERE user_id = ? AND level_id"
                                    + " = ?"); ) {
                check.setObject(1, userId);
                check.setObject(2, levelId);
                try (ResultSet rs = check.executeQuery()) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt("stars")).isEqualTo(2);
                    assertThat(rs.getInt("best_score")).isEqualTo(90);
                    assertThat(rs.getBoolean("concept_done")).isTrue();
                    assertThat(rs.getBoolean("visualize_done")).isTrue();
                }
            }
        }
    }

    @Test
    void submissionsConstraintsAndIdempotencyEnforced() throws SQLException {
        UUID userId = UUID.randomUUID();
        UUID worldId = UUID.randomUUID();
        UUID algoId = UUID.randomUUID();
        UUID verId = UUID.randomUUID();
        UUID problemId = UUID.randomUUID();
        UUID subId = UUID.randomUUID();

        try (Connection conn = openConnection()) {
            try (PreparedStatement insUser =
                    conn.prepareStatement(
                            "INSERT INTO users (id, email, username) VALUES (?, ?, ?)")) {
                insUser.setObject(1, userId);
                insUser.setString(2, "subtest@example.com");
                insUser.setString(3, "subtest_user");
                insUser.executeUpdate();
            }
            try (PreparedStatement insWorld =
                    conn.prepareStatement(
                            "INSERT INTO worlds (id, slug, title, description, sort_order)"
                                    + " VALUES (?, 'w-sub', 'WSub', 'desc', 9)")) {
                insWorld.setObject(1, worldId);
                insWorld.executeUpdate();
            }
            try (PreparedStatement insAlgo =
                    conn.prepareStatement(
                            "INSERT INTO algorithms (id, world_id, slug, title, category,"
                                    + " difficulty, sort_order) VALUES (?, ?, 'algo-sub',"
                                    + " 'AlgoSub', 'Searching', 'beginner', 1)")) {
                insAlgo.setObject(1, algoId);
                insAlgo.setObject(2, worldId);
                insAlgo.executeUpdate();
            }
            try (PreparedStatement insVer =
                    conn.prepareStatement(
                            "INSERT INTO algorithm_versions (id, algorithm_id, version_number,"
                                    + " schema_version, content_hash, concept_md, complexity_json,"
                                    + " pseudocode_json, viz_spec_json, is_published, reviewed_by)"
                                    + " VALUES (?, ?, 1, 'v1', 'hash-sub', '# c', '{}'::jsonb,"
                                    + " '{}'::jsonb, '{}'::jsonb, TRUE, 'peer')")) {
                insVer.setObject(1, verId);
                insVer.setObject(2, algoId);
                insVer.executeUpdate();
            }
            try (PreparedStatement insProb =
                    conn.prepareStatement(
                            "INSERT INTO practice_problems (id, algorithm_version_id, slug, title,"
                                    + " difficulty, prompt_md, starter_code, sort_order) VALUES"
                                    + " (?, ?, 'prob-sub', 'ProbSub', 'easy', 'prompt',"
                                    + " '{}'::jsonb, 1)")) {
                insProb.setObject(1, problemId);
                insProb.setObject(2, verId);
                insProb.executeUpdate();
            }

            // Code size > 65536 rejected
            try (PreparedStatement insSub =
                    conn.prepareStatement(
                            "INSERT INTO submissions (id, user_id, problem_id, language, code,"
                                    + " verdict, verification_level, counts_for_xp, runtime_ms,"
                                    + " passed_count, total_count, idempotency_key) VALUES (?, ?,"
                                    + " ?, 'python', ?, 'ACCEPTED', 'SERVER_VERIFIED', TRUE, 12,"
                                    + " 10, 10, ?)")) {
                insSub.setObject(1, UUID.randomUUID());
                insSub.setObject(2, userId);
                insSub.setObject(3, problemId);
                insSub.setString(4, "a".repeat(65537));
                insSub.setString(5, "idem-too-big");
                assertThatThrownBy(insSub::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .satisfies(
                                ex ->
                                        assertThat(((SQLException) ex).getSQLState())
                                                .isEqualTo("23514"));

                // Valid insert succeeds
                insSub.setObject(1, subId);
                insSub.setString(4, "print(1)");
                insSub.setString(5, "idem-1");
                insSub.executeUpdate();

                // Duplicate (user_id, idempotency_key) rejected
                insSub.setObject(1, UUID.randomUUID());
                assertThatThrownBy(insSub::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .satisfies(
                                ex ->
                                        assertThat(((SQLException) ex).getSQLState())
                                                .isEqualTo("23505"));
            }

            // submission_test_results unique (submission_id, test_index) enforced
            try (PreparedStatement insRes =
                    conn.prepareStatement(
                            "INSERT INTO submission_test_results (id, submission_id, test_index,"
                                    + " is_sample, verdict, runtime_ms) VALUES (?, ?, 0, FALSE,"
                                    + " 'ACCEPTED', 5)")) {
                insRes.setObject(1, UUID.randomUUID());
                insRes.setObject(2, subId);
                insRes.executeUpdate();

                insRes.setObject(1, UUID.randomUUID());
                assertThatThrownBy(insRes::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .satisfies(
                                ex ->
                                        assertThat(((SQLException) ex).getSQLState())
                                                .isEqualTo("23505"));
            }

            // hint_unlocks level check (1..3) and uniqueness enforced
            try (PreparedStatement insHint =
                    conn.prepareStatement(
                            "INSERT INTO hint_unlocks (id, user_id, problem_id, hint_level)"
                                    + " VALUES (?, ?, ?, ?)")) {
                insHint.setObject(1, UUID.randomUUID());
                insHint.setObject(2, userId);
                insHint.setObject(3, problemId);
                insHint.setInt(4, 4);
                assertThatThrownBy(insHint::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .satisfies(
                                ex ->
                                        assertThat(((SQLException) ex).getSQLState())
                                                .isEqualTo("23514"));

                insHint.setInt(4, 1);
                insHint.executeUpdate();

                insHint.setObject(1, UUID.randomUUID());
                assertThatThrownBy(insHint::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .satisfies(
                                ex ->
                                        assertThat(((SQLException) ex).getSQLState())
                                                .isEqualTo("23505"));
            }

            // problem_status uniqueness enforced
            try (PreparedStatement insStatus =
                    conn.prepareStatement(
                            "INSERT INTO problem_status (id, user_id, problem_id, status,"
                                    + " attempts, failed_attempts, verification_level) VALUES"
                                    + " (?, ?, ?, 'SOLVED', 1, 0, 'SERVER_VERIFIED')")) {
                insStatus.setObject(1, UUID.randomUUID());
                insStatus.setObject(2, userId);
                insStatus.setObject(3, problemId);
                insStatus.executeUpdate();

                insStatus.setObject(1, UUID.randomUUID());
                assertThatThrownBy(insStatus::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .satisfies(
                                ex ->
                                        assertThat(((SQLException) ex).getSQLState())
                                                .isEqualTo("23505"));
            }
        }
    }
}
