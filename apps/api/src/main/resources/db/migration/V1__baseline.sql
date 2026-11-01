-- =============================================================================
-- V1__baseline.sql
-- Baseline migration for AlgoLevel database schema.
-- Note: Real production table schemas (users, tracks, submissions) begin in Phase 2.
-- =============================================================================

-- Create schema version baseline marker table
CREATE TABLE IF NOT EXISTS schema_baseline_marker (
    id SERIAL PRIMARY KEY,
    initialized_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    description VARCHAR(255) NOT NULL
);

INSERT INTO schema_baseline_marker (description)
VALUES ('Phase 1 foundation baseline established');

