# ADR-011: Immutable Content Versioning Rules

## Status

Accepted

## Context

Curriculum algorithms evolve over time (clarified explanations, fixed edge cases, updated quiz questions or test cases). Mutating a published algorithm in place would invalidate historical student quiz attempts, submissions, and progress records.

## Decision

1. **Identity vs Snapshot**: `algorithms` holds the stable identity (`id`, `slug`, `world_id`, `published_version_id`), while `algorithm_versions` stores immutable snapshots (`version_number`, `content_hash`, `status` in `draft | published | archived`, and `body` JSONB).
2. **Immutability**: Once an `algorithm_version` reaches `published` status, it is **never updated**. This is enforced both in the backend service layer and via a PostgreSQL `BEFORE UPDATE` trigger.
3. **Single Published Version**: A partial unique index (`WHERE status = 'published'`) guarantees at most one published version per `algorithm_id` at any time.
4. **Progress & Quiz Binding**: Student `quiz_questions`, `submissions`, and `user_algorithm_progress` reference `algorithm_version_id`, preserving exact historical accuracy.

## Consequences

- **Positive**: Complete auditability, zero retroactive breakage of student progress/submissions, and safe rollbacks by repointing `published_version_id`.
- **Negative**: Any content edit creates a new `algorithm_version` row, requiring clean archiving of the prior published version in a single transaction.
