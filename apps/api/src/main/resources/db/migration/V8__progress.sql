CREATE TABLE user_level_progress (
    id UUID PRIMARY KEY,
    user_id UUID REFERENCES users(id) ON DELETE CASCADE,
    anonymous_id VARCHAR(128),
    level_id UUID NOT NULL REFERENCES levels(id) ON DELETE CASCADE,
    algorithm_version_id UUID REFERENCES algorithm_versions(id),
    status VARCHAR(24) NOT NULL DEFAULT 'UNLOCKED'
        CHECK (status IN ('LOCKED', 'UNLOCKED', 'IN_PROGRESS', 'COMPLETED')),
    stars INTEGER NOT NULL DEFAULT 0 CHECK (stars BETWEEN 0 AND 3),
    best_score INTEGER NOT NULL DEFAULT 0 CHECK (best_score BETWEEN 0 AND 100),
    concept_done BOOLEAN NOT NULL DEFAULT FALSE,
    visualize_done BOOLEAN NOT NULL DEFAULT FALSE,
    code_done BOOLEAN NOT NULL DEFAULT FALSE,
    practice_done BOOLEAN NOT NULL DEFAULT FALSE,
    quiz_done BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_progress_owner CHECK ((user_id IS NOT NULL) <> (anonymous_id IS NOT NULL))
);

CREATE UNIQUE INDEX uq_progress_user_level
    ON user_level_progress (user_id, level_id)
    WHERE user_id IS NOT NULL;

CREATE UNIQUE INDEX uq_progress_anon_level
    ON user_level_progress (anonymous_id, level_id)
    WHERE anonymous_id IS NOT NULL;

CREATE TABLE quiz_attempts (
    id UUID PRIMARY KEY,
    user_id UUID REFERENCES users(id) ON DELETE CASCADE,
    anonymous_id VARCHAR(128),
    algorithm_id UUID NOT NULL REFERENCES algorithms(id) ON DELETE CASCADE,
    algorithm_version_id UUID NOT NULL REFERENCES algorithm_versions(id),
    question_order JSONB NOT NULL,
    option_orders JSONB NOT NULL,
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ NOT NULL,
    submitted_at TIMESTAMPTZ,
    score INTEGER CHECK (score BETWEEN 0 AND 100),
    correct_count INTEGER,
    total_questions INTEGER NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'SUBMITTED', 'EXPIRED')),
    idempotency_key VARCHAR(128),
    CONSTRAINT chk_attempt_owner CHECK ((user_id IS NOT NULL) <> (anonymous_id IS NOT NULL))
);

CREATE UNIQUE INDEX uq_active_attempt_user_algo
    ON quiz_attempts (user_id, algorithm_id)
    WHERE user_id IS NOT NULL AND status = 'ACTIVE';

CREATE UNIQUE INDEX uq_active_attempt_anon_algo
    ON quiz_attempts (anonymous_id, algorithm_id)
    WHERE anonymous_id IS NOT NULL AND status = 'ACTIVE';

CREATE INDEX idx_quiz_attempts_user_algo ON quiz_attempts (user_id, algorithm_id, started_at DESC);
CREATE INDEX idx_quiz_attempts_anon_algo ON quiz_attempts (anonymous_id, algorithm_id, started_at DESC);

CREATE TABLE quiz_attempt_answers (
    id UUID PRIMARY KEY,
    attempt_id UUID NOT NULL REFERENCES quiz_attempts(id) ON DELETE CASCADE,
    question_id UUID NOT NULL REFERENCES quiz_questions(id) ON DELETE CASCADE,
    selected_option_key VARCHAR(32) NOT NULL,
    is_correct BOOLEAN NOT NULL,
    CONSTRAINT uq_attempt_answer_question UNIQUE (attempt_id, question_id)
);

CREATE TABLE missed_questions (
    id UUID PRIMARY KEY,
    user_id UUID REFERENCES users(id) ON DELETE CASCADE,
    anonymous_id VARCHAR(128),
    question_id UUID NOT NULL REFERENCES quiz_questions(id) ON DELETE CASCADE,
    algorithm_id UUID NOT NULL REFERENCES algorithms(id) ON DELETE CASCADE,
    miss_count INTEGER NOT NULL DEFAULT 1,
    last_missed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_missed_owner CHECK ((user_id IS NOT NULL) <> (anonymous_id IS NOT NULL))
);

CREATE UNIQUE INDEX uq_missed_user_question
    ON missed_questions (user_id, question_id)
    WHERE user_id IS NOT NULL;

CREATE UNIQUE INDEX uq_missed_anon_question
    ON missed_questions (anonymous_id, question_id)
    WHERE anonymous_id IS NOT NULL;

CREATE OR REPLACE FUNCTION merge_guest_progress(p_anonymous_id VARCHAR, p_user_id UUID)
RETURNS INTEGER AS $$
DECLARE
    v_merged INTEGER := 0;
    v_guest RECORD;
    v_existing RECORD;
BEGIN
    IF p_anonymous_id IS NULL OR p_user_id IS NULL THEN
        RETURN 0;
    END IF;

    FOR v_guest IN
        SELECT * FROM user_level_progress WHERE anonymous_id = p_anonymous_id
    LOOP
        SELECT * INTO v_existing
        FROM user_level_progress
        WHERE user_id = p_user_id AND level_id = v_guest.level_id;

        IF NOT FOUND THEN
            UPDATE user_level_progress
            SET user_id = p_user_id,
                anonymous_id = NULL,
                updated_at = NOW()
            WHERE id = v_guest.id;
        ELSE
            UPDATE user_level_progress
            SET stars = GREATEST(v_existing.stars, v_guest.stars),
                best_score = GREATEST(v_existing.best_score, v_guest.best_score),
                concept_done = v_existing.concept_done OR v_guest.concept_done,
                visualize_done = v_existing.visualize_done OR v_guest.visualize_done,
                code_done = v_existing.code_done OR v_guest.code_done,
                practice_done = v_existing.practice_done OR v_guest.practice_done,
                quiz_done = v_existing.quiz_done OR v_guest.quiz_done,
                status = CASE
                    WHEN v_existing.status = 'COMPLETED' OR v_guest.status = 'COMPLETED' THEN 'COMPLETED'
                    WHEN v_existing.status = 'IN_PROGRESS' OR v_guest.status = 'IN_PROGRESS' THEN 'IN_PROGRESS'
                    WHEN v_existing.status = 'UNLOCKED' OR v_guest.status = 'UNLOCKED' THEN 'UNLOCKED'
                    ELSE v_existing.status
                END,
                algorithm_version_id = COALESCE(
                    CASE WHEN v_guest.stars > v_existing.stars THEN v_guest.algorithm_version_id ELSE v_existing.algorithm_version_id END,
                    v_existing.algorithm_version_id,
                    v_guest.algorithm_version_id
                ),
                completed_at = COALESCE(
                    LEAST(v_existing.completed_at, v_guest.completed_at),
                    v_existing.completed_at,
                    v_guest.completed_at
                ),
                updated_at = NOW()
            WHERE id = v_existing.id;

            DELETE FROM user_level_progress WHERE id = v_guest.id;
        END IF;

        v_merged := v_merged + 1;
    END LOOP;

    -- Expire guest active attempts that would collide with user active attempts, then transfer
    UPDATE quiz_attempts g
    SET status = 'EXPIRED'
    WHERE g.anonymous_id = p_anonymous_id
      AND g.status = 'ACTIVE'
      AND EXISTS (
          SELECT 1 FROM quiz_attempts u
          WHERE u.user_id = p_user_id AND u.algorithm_id = g.algorithm_id AND u.status = 'ACTIVE'
      );

    UPDATE quiz_attempts
    SET user_id = p_user_id,
        anonymous_id = NULL
    WHERE anonymous_id = p_anonymous_id;

    RETURN v_merged;
END;
$$ LANGUAGE plpgsql;
