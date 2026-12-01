# ADR-008: Database Schema Conventions, IDs, Timestamps, and Content Versioning

## Status

Accepted

## Context

Phase 2 introduces persistent PostgreSQL schemas for authentication, user profiles, and analytics, while subsequent phases add curriculum content, submissions, and progress tracking. Establishing consistent conventions now prevents costly migrations and schema drift across modules.

## Decision

### 1. Primary Keys: UUIDv7

- All core domain tables use `UUID` primary keys generated with **UUIDv7** (time-ordered 48-bit millisecond timestamp + 74 bits of randomness).
- Unlike `BIGINT` sequences, UUIDs do not leak user/submission counts or allow trivial enumeration in URLs, and unlike random UUIDv4, UUIDv7 preserves B-tree index locality for inserts.
- Small static lookup tables (`roles`) use `SMALLINT` or `UUID` (we use `UUID` consistently across entities, with `code` as a unique natural key).

### 2. Timestamps: `TIMESTAMPTZ` Everywhere

- Every timestamp column uses PostgreSQL `TIMESTAMPTZ` (`TIMESTAMP WITH TIME ZONE`), defaulting to `NOW()` in UTC.
- Application code maps these to `java.time.Instant` (never `LocalDateTime`).

### 3. Soft Delete Policy

- **Soft delete only where needed**: `users` includes `deleted_at TIMESTAMPTZ NULL` to support account deactivation, auditability, and foreign-key integrity without orphaning historical records.
- **Hard delete / TTL purge**: Ephemeral security tables (`refresh_tokens`, `email_verification_tokens`, `password_reset_tokens`) are hard-deleted or pruned by scheduled cleanup once expired/revoked.
- **Immutable append-only**: `algorithm_versions`, `submissions`, and `analytics_events` are never updated or soft-deleted.

### 4. Naming Conventions

- **Tables**: plural `snake_case` (e.g., `users`, `user_profiles`, `refresh_tokens`).
- **Columns**: `snake_case`, booleans prefixed with `is_` (`is_email_verified`), timestamps suffixed with `_at` (`created_at`, `expires_at`, `revoked_at`).
- **Constraints & Indexes**:
  - Primary key: `pk_<table>`
  - Unique constraint / index: `uq_<table>_<columns>`
  - Foreign key: `fk_<table>_<referenced_table>`
  - Non-unique index: `idx_<table>_<columns>`

### 5. Content Versioning Model (`algorithms` + `algorithm_versions`)

- Curriculum content separates mutable identity (`algorithms`: `id`, `slug`, `published_version_id`) from immutable snapshots (`algorithm_versions`: `id`, `algorithm_id`, `version_number`, `starter_code`, `reference_code`, `test_cases`).
- Student `submissions` and `execution_runs` reference `algorithm_version_id` directly so updating a problem statement or reference solution in Phase 3+ never corrupts past submissions or divergence traces.

## Consequences

- **Positive**: Uniform JPA/Flyway patterns across all 12 domain modules, B-tree friendly UUIDs, zero timezone ambiguity, and safe content evolution.
- **Negative**: UUIDs require 16 bytes vs 8 bytes for `BIGINT` (negligible at AlgoLevel's scale) and application-side UUIDv7 generation utility.
