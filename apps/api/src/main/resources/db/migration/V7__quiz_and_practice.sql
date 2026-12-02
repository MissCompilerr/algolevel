-- =============================================================================
-- V7__quiz_and_practice.sql
-- Version-scoped quiz questions, practice problems, test cases, and hints.
-- =============================================================================

-- 1. Quiz Questions (linked to immutable algorithm_version)
CREATE TABLE quiz_questions (
    id                   UUID PRIMARY KEY,
    algorithm_version_id UUID NOT NULL,
    question_key         VARCHAR(64) NOT NULL,
    prompt               TEXT NOT NULL,
    options              JSONB NOT NULL,
    correct_option_key   VARCHAR(16) NOT NULL,
    explanation          TEXT NOT NULL,
    difficulty           VARCHAR(16) NOT NULL,
    sort_order           INTEGER NOT NULL,
    CONSTRAINT uq_quiz_questions_ver_key UNIQUE (algorithm_version_id, question_key),
    CONSTRAINT chk_quiz_difficulty CHECK (difficulty IN ('easy', 'medium', 'hard')),
    CONSTRAINT fk_quiz_questions_version FOREIGN KEY (algorithm_version_id) REFERENCES algorithm_versions (id) ON DELETE CASCADE
);

CREATE INDEX idx_quiz_questions_version_order ON quiz_questions (algorithm_version_id, sort_order);

-- 2. Practice Problems
CREATE TABLE practice_problems (
    id                   UUID PRIMARY KEY,
    algorithm_version_id UUID NOT NULL,
    slug                 VARCHAR(80) NOT NULL,
    title                VARCHAR(160) NOT NULL,
    difficulty           VARCHAR(16) NOT NULL,
    prompt_md            TEXT NOT NULL,
    starter_code         JSONB NOT NULL,
    sort_order           INTEGER NOT NULL,
    CONSTRAINT uq_practice_problems_ver_slug UNIQUE (algorithm_version_id, slug),
    CONSTRAINT chk_practice_difficulty CHECK (difficulty IN ('easy', 'medium', 'hard')),
    CONSTRAINT fk_practice_problems_version FOREIGN KEY (algorithm_version_id) REFERENCES algorithm_versions (id) ON DELETE CASCADE
);

CREATE INDEX idx_practice_problems_version_order ON practice_problems (algorithm_version_id, sort_order);

-- 3. Practice Test Cases (with is_hidden flag)
CREATE TABLE problem_test_cases (
    id                  UUID PRIMARY KEY,
    practice_problem_id UUID NOT NULL,
    label               VARCHAR(120) NOT NULL,
    input_payload       JSONB NOT NULL,
    expected_output     JSONB NOT NULL,
    is_hidden           BOOLEAN NOT NULL DEFAULT FALSE,
    sort_order          INTEGER NOT NULL,
    CONSTRAINT fk_problem_test_cases_problem FOREIGN KEY (practice_problem_id) REFERENCES practice_problems (id) ON DELETE CASCADE
);

CREATE INDEX idx_problem_test_cases_problem_order ON problem_test_cases (practice_problem_id, sort_order);

-- 4. Practice Hints
CREATE TABLE problem_hints (
    id                  UUID PRIMARY KEY,
    practice_problem_id UUID NOT NULL,
    hint_text           TEXT NOT NULL,
    sort_order          INTEGER NOT NULL,
    CONSTRAINT fk_problem_hints_problem FOREIGN KEY (practice_problem_id) REFERENCES practice_problems (id) ON DELETE CASCADE
);

CREATE INDEX idx_problem_hints_problem_order ON problem_hints (practice_problem_id, sort_order);
