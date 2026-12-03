-- =============================================================================
-- V6__content.sql
-- Versioned curriculum content schema: worlds, algorithms, immutable
-- algorithm_versions, levels, and level_prerequisites (ADR-011).
-- =============================================================================

-- 1. Worlds (DSA, DAA)
CREATE TABLE worlds (
    id           UUID PRIMARY KEY,
    slug         VARCHAR(32) NOT NULL,
    title        VARCHAR(120) NOT NULL,
    description  TEXT NOT NULL,
    sort_order   INTEGER NOT NULL,
    is_published BOOLEAN NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_worlds_slug UNIQUE (slug),
    CONSTRAINT uq_worlds_sort_order UNIQUE (sort_order)
);

INSERT INTO worlds (id, slug, title, description, sort_order, is_published)
VALUES
    (
        '01930000-0010-7000-8000-000000000001',
        'dsa',
        'Data Structures & Algorithms',
        'Core searching, sorting, trees, and graph traversal patterns.',
        1,
        TRUE
    ),
    (
        '01930000-0010-7000-8000-000000000002',
        'daa',
        'Design & Analysis of Algorithms',
        'Divide and conquer, recurrence analysis, greedy, and dynamic programming.',
        2,
        TRUE
    )
ON CONFLICT (slug) DO NOTHING;

-- 2. Algorithms (mutable identity anchor)
CREATE TABLE algorithms (
    id                   UUID PRIMARY KEY,
    world_id             UUID NOT NULL,
    slug                 VARCHAR(80) NOT NULL,
    category             VARCHAR(64) NOT NULL,
    difficulty           VARCHAR(24) NOT NULL,
    published_version_id UUID,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_algorithms_slug UNIQUE (slug),
    CONSTRAINT fk_algorithms_worlds FOREIGN KEY (world_id) REFERENCES worlds (id) ON DELETE RESTRICT
);

CREATE INDEX idx_algorithms_world_id ON algorithms (world_id);

-- 3. Algorithm Versions (immutable snapshots once published)
CREATE TABLE algorithm_versions (
    id             UUID PRIMARY KEY,
    algorithm_id   UUID NOT NULL,
    version_number INTEGER NOT NULL,
    title          VARCHAR(160) NOT NULL,
    content_hash   VARCHAR(64) NOT NULL,
    status         VARCHAR(16) NOT NULL,
    body           JSONB NOT NULL,
    reviewed_by    VARCHAR(120),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    published_at   TIMESTAMPTZ,
    CONSTRAINT uq_algorithm_versions_num UNIQUE (algorithm_id, version_number),
    CONSTRAINT chk_algorithm_versions_status CHECK (status IN ('draft', 'published', 'archived')),
    CONSTRAINT fk_algorithm_versions_algorithms FOREIGN KEY (algorithm_id) REFERENCES algorithms (id) ON DELETE CASCADE
);

CREATE INDEX idx_algorithm_versions_algo_status ON algorithm_versions (algorithm_id, status);
CREATE UNIQUE INDEX uq_algorithm_versions_one_published
    ON algorithm_versions (algorithm_id)
    WHERE status = 'published';

ALTER TABLE algorithms
    ADD CONSTRAINT fk_algorithms_published_version
    FOREIGN KEY (published_version_id) REFERENCES algorithm_versions (id) ON DELETE SET NULL;

-- Enforce immutability of published algorithm_versions (only status transition published -> archived allowed)
CREATE OR REPLACE FUNCTION prevent_published_version_update()
RETURNS TRIGGER AS $$
BEGIN
    IF OLD.status = 'published' THEN
        IF NEW.status = 'archived'
           AND NEW.algorithm_id = OLD.algorithm_id
           AND NEW.version_number = OLD.version_number
           AND NEW.title = OLD.title
           AND NEW.content_hash = OLD.content_hash
           AND NEW.body = OLD.body THEN
            RETURN NEW;
        END IF;
        RAISE EXCEPTION 'Published algorithm_version % is immutable and cannot be modified', OLD.id;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_algorithm_versions_immutable
    BEFORE UPDATE ON algorithm_versions
    FOR EACH ROW
    EXECUTE FUNCTION prevent_published_version_update();

-- 4. Levels (map nodes per world)
CREATE TABLE levels (
    id           UUID PRIMARY KEY,
    world_id     UUID NOT NULL,
    algorithm_id UUID NOT NULL,
    slug         VARCHAR(80) NOT NULL,
    title        VARCHAR(160) NOT NULL,
    sort_order   INTEGER NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_levels_slug UNIQUE (slug),
    CONSTRAINT uq_levels_world_order UNIQUE (world_id, sort_order),
    CONSTRAINT fk_levels_worlds FOREIGN KEY (world_id) REFERENCES worlds (id) ON DELETE CASCADE,
    CONSTRAINT fk_levels_algorithms FOREIGN KEY (algorithm_id) REFERENCES algorithms (id) ON DELETE CASCADE
);

-- 5. Level Prerequisites
CREATE TABLE level_prerequisites (
    level_id              UUID NOT NULL,
    prerequisite_level_id UUID NOT NULL,
    CONSTRAINT pk_level_prerequisites PRIMARY KEY (level_id, prerequisite_level_id),
    CONSTRAINT chk_level_prereq_not_self CHECK (level_id <> prerequisite_level_id),
    CONSTRAINT fk_level_prereq_level FOREIGN KEY (level_id) REFERENCES levels (id) ON DELETE CASCADE,
    CONSTRAINT fk_level_prereq_target FOREIGN KEY (prerequisite_level_id) REFERENCES levels (id) ON DELETE CASCADE
);
