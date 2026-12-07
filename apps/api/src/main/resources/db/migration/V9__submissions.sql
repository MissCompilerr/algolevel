-- Phase 7: Practice submissions, per-test results, hint unlocks, and problem status

CREATE TABLE submissions (
    id                 UUID PRIMARY KEY,
    user_id            UUID REFERENCES users (id) ON DELETE CASCADE,
    anonymous_id       VARCHAR(128),
    problem_id         UUID NOT NULL REFERENCES practice_problems (id) ON DELETE CASCADE,
    language           VARCHAR(16) NOT NULL,
    code               TEXT NOT NULL,
    verdict            VARCHAR(24) NOT NULL,
    verification_level VARCHAR(24) NOT NULL,
    counts_for_xp      BOOLEAN NOT NULL DEFAULT FALSE,
    runtime_ms         INTEGER,
    passed_count       INTEGER NOT NULL DEFAULT 0,
    total_count        INTEGER NOT NULL DEFAULT 0,
    idempotency_key    VARCHAR(128),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_submission_owner CHECK ((user_id IS NOT NULL) <> (anonymous_id IS NOT NULL)),
    CONSTRAINT chk_submission_language CHECK (language IN ('python', 'java', 'cpp')),
    CONSTRAINT chk_submission_code_size CHECK (char_length(code) BETWEEN 1 AND 65536),
    CONSTRAINT chk_submission_verdict CHECK (
        verdict IN (
            'ACCEPTED',
            'WRONG_ANSWER',
            'TIME_LIMIT',
            'RUNTIME_ERROR',
            'COMPILE_ERROR',
            'JUDGE_UNAVAILABLE'
        )
    ),
    CONSTRAINT chk_submission_verification CHECK (
        verification_level IN ('SERVER_VERIFIED', 'SELF_VERIFIED')
    ),
    CONSTRAINT chk_submission_runtime CHECK (runtime_ms IS NULL OR runtime_ms >= 0),
    CONSTRAINT chk_submission_counts CHECK (passed_count >= 0 AND total_count >= 0)
);

CREATE INDEX idx_submissions_user_problem_created
    ON submissions (user_id, problem_id, created_at DESC)
    WHERE user_id IS NOT NULL;

CREATE INDEX idx_submissions_anon_problem_created
    ON submissions (anonymous_id, problem_id, created_at DESC)
    WHERE anonymous_id IS NOT NULL;

CREATE UNIQUE INDEX uq_submissions_user_idempotency
    ON submissions (user_id, idempotency_key)
    WHERE user_id IS NOT NULL AND idempotency_key IS NOT NULL;

CREATE UNIQUE INDEX uq_submissions_anon_idempotency
    ON submissions (anonymous_id, idempotency_key)
    WHERE anonymous_id IS NOT NULL AND idempotency_key IS NOT NULL;

CREATE TABLE submission_test_results (
    id            UUID PRIMARY KEY,
    submission_id UUID NOT NULL REFERENCES submissions (id) ON DELETE CASCADE,
    test_case_id  UUID REFERENCES problem_test_cases (id) ON DELETE SET NULL,
    test_index    INTEGER NOT NULL CHECK (test_index >= 0),
    is_sample     BOOLEAN NOT NULL DEFAULT FALSE,
    verdict       VARCHAR(24) NOT NULL,
    runtime_ms    INTEGER CHECK (runtime_ms IS NULL OR runtime_ms >= 0),
    CONSTRAINT uq_submission_test_index UNIQUE (submission_id, test_index),
    CONSTRAINT chk_test_result_verdict CHECK (
        verdict IN (
            'ACCEPTED',
            'WRONG_ANSWER',
            'TIME_LIMIT',
            'RUNTIME_ERROR',
            'COMPILE_ERROR',
            'JUDGE_UNAVAILABLE'
        )
    )
);

CREATE TABLE hint_unlocks (
    id           UUID PRIMARY KEY,
    user_id      UUID REFERENCES users (id) ON DELETE CASCADE,
    anonymous_id VARCHAR(128),
    problem_id   UUID NOT NULL REFERENCES practice_problems (id) ON DELETE CASCADE,
    hint_level   INTEGER NOT NULL CHECK (hint_level BETWEEN 1 AND 3),
    unlocked_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_hint_unlock_owner CHECK ((user_id IS NOT NULL) <> (anonymous_id IS NOT NULL))
);

CREATE UNIQUE INDEX uq_hint_unlock_user
    ON hint_unlocks (user_id, problem_id, hint_level)
    WHERE user_id IS NOT NULL;

CREATE UNIQUE INDEX uq_hint_unlock_anon
    ON hint_unlocks (anonymous_id, problem_id, hint_level)
    WHERE anonymous_id IS NOT NULL;

CREATE TABLE problem_status (
    id                 UUID PRIMARY KEY,
    user_id            UUID REFERENCES users (id) ON DELETE CASCADE,
    anonymous_id       VARCHAR(128),
    problem_id         UUID NOT NULL REFERENCES practice_problems (id) ON DELETE CASCADE,
    status             VARCHAR(24) NOT NULL DEFAULT 'UNSOLVED',
    attempts           INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    failed_attempts    INTEGER NOT NULL DEFAULT 0 CHECK (failed_attempts >= 0),
    solved_at          TIMESTAMPTZ,
    verification_level VARCHAR(24),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_problem_status_owner CHECK ((user_id IS NOT NULL) <> (anonymous_id IS NOT NULL)),
    CONSTRAINT chk_problem_status_state CHECK (
        status IN ('UNSOLVED', 'ATTEMPTED', 'SELF_VERIFIED', 'SOLVED')
    ),
    CONSTRAINT chk_problem_status_verification CHECK (
        verification_level IS NULL OR verification_level IN ('SERVER_VERIFIED', 'SELF_VERIFIED')
    )
);

CREATE UNIQUE INDEX uq_problem_status_user
    ON problem_status (user_id, problem_id)
    WHERE user_id IS NOT NULL;

CREATE UNIQUE INDEX uq_problem_status_anon
    ON problem_status (anonymous_id, problem_id)
    WHERE anonymous_id IS NOT NULL;
