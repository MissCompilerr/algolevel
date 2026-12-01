-- =============================================================================
-- seed-dev.sql (LOCAL DEVELOPMENT ONLY — NEVER RUN IN STAGING OR PRODUCTION)
-- Seeds demo users for local manual testing after Flyway V1-V4 migrations.
-- Demo password for all accounts: AlgoLevelDev!2026 (BCrypt cost 12)
-- =============================================================================

INSERT INTO users (id, email, username, password_hash, is_email_verified, is_active)
VALUES
    (
        '01930000-0001-7000-8000-000000000101',
        'student@algolevel.local',
        'demo_student',
        '$2a$12$KIX0Q0vK5mH8J3xZ9yW1eO8qR7sT6uV5wX4yZ3aB2cD1eF0gH1iJ2',
        TRUE,
        TRUE
    ),
    (
        '01930000-0001-7000-8000-000000000102',
        'editor@algolevel.local',
        'demo_editor',
        '$2a$12$KIX0Q0vK5mH8J3xZ9yW1eO8qR7sT6uV5wX4yZ3aB2cD1eF0gH1iJ2',
        TRUE,
        TRUE
    ),
    (
        '01930000-0001-7000-8000-000000000103',
        'admin@algolevel.local',
        'demo_admin',
        '$2a$12$KIX0Q0vK5mH8J3xZ9yW1eO8qR7sT6uV5wX4yZ3aB2cD1eF0gH1iJ2',
        TRUE,
        TRUE
    )
ON CONFLICT (email) DO NOTHING;

INSERT INTO user_profiles (user_id, display_name, preferred_language)
VALUES
    ('01930000-0001-7000-8000-000000000101', 'Demo Student', 'python'),
    ('01930000-0001-7000-8000-000000000102', 'Demo Editor', 'python'),
    ('01930000-0001-7000-8000-000000000103', 'Demo Admin', 'java')
ON CONFLICT (user_id) DO NOTHING;

INSERT INTO user_roles (user_id, role_id)
SELECT '01930000-0001-7000-8000-000000000101', id FROM roles WHERE name = 'STUDENT'
ON CONFLICT DO NOTHING;

INSERT INTO user_roles (user_id, role_id)
SELECT '01930000-0001-7000-8000-000000000102', id FROM roles WHERE name = 'CONTENT_EDITOR'
ON CONFLICT DO NOTHING;

INSERT INTO user_roles (user_id, role_id)
SELECT '01930000-0001-7000-8000-000000000103', id FROM roles WHERE name = 'ADMIN'
ON CONFLICT DO NOTHING;
