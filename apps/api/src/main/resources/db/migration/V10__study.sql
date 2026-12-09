-- =============================================================================
-- V10__study.sql
-- Phase 9: Hardened analytics_events columns/indexes + Study Mode tables + SQL views.
-- =============================================================================

ALTER TABLE analytics_events
    ADD COLUMN IF NOT EXISTS event_id UUID,
    ADD COLUMN IF NOT EXISTS session_id UUID,
    ADD COLUMN IF NOT EXISTS schema_version INT NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS client_occurred_at TIMESTAMPTZ;

CREATE UNIQUE INDEX IF NOT EXISTS uq_analytics_events_event_id
    ON analytics_events (event_id) WHERE event_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_analytics_events_session_time
    ON analytics_events (session_id, occurred_at DESC) WHERE session_id IS NOT NULL;

CREATE TABLE study_invites (
    id             UUID PRIMARY KEY,
    code           VARCHAR(32) NOT NULL UNIQUE,
    intended_group VARCHAR(1) CHECK (intended_group IS NULL OR intended_group IN ('A', 'B')),
    created_by     UUID REFERENCES users (id) ON DELETE SET NULL,
    used_at        TIMESTAMPTZ,
    expires_at     TIMESTAMPTZ NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE study_participants (
    id                   UUID PRIMARY KEY,
    pseudonymous_code    VARCHAR(32) NOT NULL UNIQUE,
    invite_id            UUID NOT NULL UNIQUE REFERENCES study_invites (id) ON DELETE RESTRICT,
    assigned_group       VARCHAR(1) NOT NULL CHECK (assigned_group IN ('A', 'B')),
    consented_at         TIMESTAMPTZ,
    consent_version      VARCHAR(16),
    pre_quiz_score       INT CHECK (pre_quiz_score IS NULL OR (pre_quiz_score BETWEEN 0 AND 100)),
    pre_quiz_completed_at TIMESTAMPTZ,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE study_sessions (
    id                   UUID PRIMARY KEY,
    participant_id       UUID NOT NULL REFERENCES study_participants (id) ON DELETE CASCADE,
    algorithm_slug       VARCHAR(64) NOT NULL,
    status               VARCHAR(24) NOT NULL CHECK (
        status IN ('IN_PROGRESS', 'READY_FOR_QUIZ', 'PASSED', 'FAILED_MAX_ATTEMPTS', 'ABANDONED')
    ),
    started_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    learning_ended_at    TIMESTAMPTZ,
    passed_at            TIMESTAMPTZ,
    ended_at             TIMESTAMPTZ,
    attempts_count       INT NOT NULL DEFAULT 0 CHECK (attempts_count >= 0),
    first_attempt_score  INT CHECK (first_attempt_score IS NULL OR (first_attempt_score BETWEEN 0 AND 100)),
    passing_score        INT CHECK (passing_score IS NULL OR (passing_score BETWEEN 0 AND 100)),
    time_to_pass_seconds BIGINT CHECK (time_to_pass_seconds IS NULL OR time_to_pass_seconds >= 0),
    last_active_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_study_session_participant_algo UNIQUE (participant_id, algorithm_slug)
);

CREATE INDEX idx_study_sessions_algo_status ON study_sessions (algorithm_slug, status);

CREATE TABLE study_responses (
    id                UUID PRIMARY KEY,
    session_id        UUID NOT NULL UNIQUE REFERENCES study_sessions (id) ON DELETE CASCADE,
    participant_id    UUID NOT NULL REFERENCES study_participants (id) ON DELETE CASCADE,
    confidence_rating INT NOT NULL CHECK (confidence_rating BETWEEN 1 AND 5),
    feedback          TEXT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- =============================================================================
-- Analytics & Study Views (Phase 9 Section D)
-- =============================================================================

CREATE OR REPLACE VIEW v_analytics_funnel AS
SELECT
    COALESCE(properties ->> 'algorithm', 'unknown') AS algorithm,
    COUNT(DISTINCT COALESCE(user_id::text, anonymous_id::text)) FILTER (WHERE event_name = 'viz_opened') AS viz_opened_users,
    COUNT(DISTINCT COALESCE(user_id::text, anonymous_id::text)) FILTER (WHERE event_name = 'viz_completed') AS viz_completed_users,
    COUNT(DISTINCT COALESCE(user_id::text, anonymous_id::text)) FILTER (WHERE event_name = 'quiz_started') AS quiz_started_users,
    COUNT(DISTINCT COALESCE(user_id::text, anonymous_id::text)) FILTER (WHERE event_name = 'quiz_passed') AS quiz_passed_users,
    COUNT(DISTINCT COALESCE(user_id::text, anonymous_id::text)) FILTER (WHERE event_name = 'level_completed') AS level_completed_users
FROM analytics_events
WHERE properties ->> 'algorithm' IS NOT NULL
GROUP BY COALESCE(properties ->> 'algorithm', 'unknown');

CREATE OR REPLACE VIEW v_analytics_debug_usage AS
SELECT
    COALESCE(properties ->> 'algorithm', 'unknown') AS algorithm,
    COUNT(*) FILTER (WHERE event_name = 'debug_run') AS debug_runs,
    COUNT(*) FILTER (WHERE event_name = 'debug_error') AS debug_errors,
    COUNT(*) FILTER (WHERE event_name = 'divergence_shown') AS divergence_shown
FROM analytics_events
WHERE event_name IN ('debug_run', 'debug_error', 'divergence_shown')
GROUP BY COALESCE(properties ->> 'algorithm', 'unknown');

CREATE OR REPLACE VIEW v_analytics_practice_summary AS
SELECT
    COALESCE(properties ->> 'algorithm', 'unknown') AS algorithm,
    COUNT(*) FILTER (WHERE event_name = 'problem_opened') AS problems_opened,
    COUNT(*) FILTER (WHERE event_name = 'problem_run') AS sample_runs,
    COUNT(*) FILTER (WHERE event_name = 'problem_submitted') AS submissions,
    COUNT(*) FILTER (
        WHERE event_name = 'problem_solved'
          AND properties ->> 'verificationLevel' = 'SELF_VERIFIED'
    ) AS self_verified_solves,
    COUNT(*) FILTER (
        WHERE event_name = 'problem_solved'
          AND properties ->> 'verificationLevel' = 'SERVER_VERIFIED'
    ) AS server_verified_solves,
    COUNT(*) FILTER (WHERE event_name = 'hint_unlocked') AS hints_unlocked
FROM analytics_events
WHERE event_name IN ('problem_opened', 'problem_run', 'problem_submitted', 'problem_solved', 'hint_unlocked')
GROUP BY COALESCE(properties ->> 'algorithm', 'unknown');

CREATE OR REPLACE VIEW v_analytics_dropoff AS
WITH ranked AS (
    SELECT
        session_id,
        event_name,
        occurred_at,
        ROW_NUMBER() OVER (PARTITION BY session_id ORDER BY occurred_at DESC, id DESC) AS rn
    FROM analytics_events
    WHERE session_id IS NOT NULL
)
SELECT
    event_name AS last_event_name,
    COUNT(*) AS sessions_ended
FROM ranked
WHERE rn = 1
GROUP BY event_name;

CREATE OR REPLACE VIEW v_study_participant_summary AS
SELECT
    p.id AS participant_id,
    p.pseudonymous_code,
    p.assigned_group,
    p.pre_quiz_score,
    s.id AS session_id,
    s.algorithm_slug,
    s.status,
    s.time_to_pass_seconds,
    s.first_attempt_score,
    s.attempts_count,
    r.confidence_rating
FROM study_participants p
LEFT JOIN study_sessions s ON s.participant_id = p.id
LEFT JOIN study_responses r ON r.session_id = s.id;
