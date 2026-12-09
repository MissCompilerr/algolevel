# Learning Analytics & Telemetry Guide

- **Event Taxonomy**: Defined in [`ADR-022`](./adr/ADR-022-analytics-event-taxonomy.md) (`viz_*`, `quiz_*`, `debug_*`, `problem_*`, `level_completed`, `hint_unlocked`, `study_*`).
- **Hardening (`POST /api/v1/analytics/events`, `/events/batch`)**:
  - Allowlisted event names, `schema_version = 1`, `event_id` idempotency, `session_id` (`30`-min idle rotation), server UTC `occurred_at` + `24h` future clock-skew check.
  - Per-event JSON cap (`4,096` bytes), max batch size (`25`), Redis rate limit (`120/min` per IP & actor, fail-open).
  - Strict PII rejection: email patterns, string properties `> 256` chars, and prohibited keys (`email`, `name`, `code`, `comment`, `feedback`, `token`) return `400 Bad Request`.
- **Consent (`ADR-024`)**: Declining the consent banner stops all client event queueing/transmission immediately while keeping the app 100% functional.
- **Retention**: `@Scheduled` daily job purges raw `analytics_events` older than `180` days.
- **SQL Views (`V10__study.sql`)**: `v_analytics_funnel`, `v_analytics_debug_usage`, `v_analytics_practice_summary`, `v_analytics_dropoff`, `v_study_participant_summary`.
