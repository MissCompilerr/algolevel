-- =============================================================================
-- V4__seed_roles.sql
-- Seed canonical RBAC roles.
-- =============================================================================

INSERT INTO roles (id, name, description)
VALUES
    ('01930000-0000-7000-8000-000000000001', 'STUDENT', 'Standard learner account'),
    ('01930000-0000-7000-8000-000000000002', 'ADMIN', 'Platform administrator with full access'),
    ('01930000-0000-7000-8000-000000000003', 'CONTENT_EDITOR', 'Curriculum and algorithm problem author')
ON CONFLICT (name) DO NOTHING;
