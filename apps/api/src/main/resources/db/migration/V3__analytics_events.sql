-- =============================================================================
-- V3__analytics_events.sql
-- Early event tracking table for user & guest visualizer sessions.
-- =============================================================================

CREATE TABLE analytics_events (
    id           UUID PRIMARY KEY,
    user_id      UUID,
    anonymous_id UUID,
    event_name   VARCHAR(64) NOT NULL,
    properties   JSONB NOT NULL DEFAULT '{}'::jsonb,
    occurred_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_analytics_events_users FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_analytics_events_actor CHECK (user_id IS NOT NULL OR anonymous_id IS NOT NULL)
);

CREATE INDEX idx_analytics_events_name_time ON analytics_events (event_name, occurred_at DESC);
CREATE INDEX idx_analytics_events_user_time ON analytics_events (user_id, occurred_at DESC) WHERE user_id IS NOT NULL;
CREATE INDEX idx_analytics_events_anon_time ON analytics_events (anonymous_id, occurred_at DESC) WHERE anonymous_id IS NOT NULL;
