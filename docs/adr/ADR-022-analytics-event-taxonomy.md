# ADR-022: Learning Analytics Event Taxonomy & Schema

- **Status**: Accepted
- **Date**: 2026-12-09
- **Context**: AlgoLevel emits client and server events (`viz_*`, `quiz_*`, `debug_*`, `problem_*`, `level_completed`, `hint_unlocked`) and now adds study events (`study_*`). To make `analytics_events` reliable for funnel, debug, practice, and study analysis without storing PII, every event must conform to an explicit allowlist and schema.

## Decision

1. **Envelope Fields**: Every event stored in `analytics_events` includes:
   - `event_id` (UUID, client-generated or server-generated for idempotency),
   - `session_id` (UUID rotated after `30` minutes of inactivity),
   - `schema_version` (`1`),
   - `occurred_at` (authoritative server UTC timestamp),
   - `client_occurred_at` (optional client timestamp, clamped/rejected on excessive skew > `24h`),
   - `user_id` or `anonymous_id` (guest events stitched to `user_id` on signup/login).
2. **Allowlisted Event Names & Emitters**:
   - **Client (`POST /api/v1/analytics/events`, `/events/batch`)**:
     - `viz_opened`, `viz_played`, `viz_completed`, `input_customized`, `step_scrubbed` (`algorithm`, `step_count`, `duration_ms`)
     - `debug_run`, `debug_error`, `divergence_shown` (`algorithm`, `language`, `error_type`, `step_count`, `diverged_step` — **never** source code)
   - **Server**:
     - `guest_session_created`
     - `quiz_started`, `quiz_submitted`, `quiz_passed`, `level_completed` (`algorithm`, `score`, `attempt_number`, `stars`)
     - `problem_opened`, `problem_run`, `problem_submitted`, `problem_solved`, `hint_unlocked` (`algorithm`, `problem_slug`, `language`, `verdict`, `verification_level`, `hint_level`)
     - `study_started`, `study_learning_ended`, `study_quiz_passed`, `study_abandoned` (`algorithm`, `group`, `attempt_number`, `time_to_pass_seconds`)
3. **Prohibited Fields**: Names, emails, IP addresses, JWTs, source code snippets, and free-text comments are strictly rejected in event properties.

## Consequences

- Unknown event names, oversized events (`> 4 KB`), oversized batches (`> 25`), or PII-like properties fail fast with `400 Bad Request`.
- Duplicate `event_id` submissions are ignored idempotently via partial unique index.
