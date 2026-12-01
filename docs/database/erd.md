# AlgoLevel Full Database ERD

This document defines the full relational schema for AlgoLevel across all phases.
Following **ADR-008**, all primary keys are `UUID` (UUIDv7), all timestamps are `TIMESTAMPTZ` (UTC), and curriculum content uses immutable `algorithm_versions`.

## Migration Scope

- **Phase 2 (`V2`–`V4`)**: `users`, `user_profiles`, `roles`, `user_roles`, `refresh_tokens`, `email_verification_tokens`, `password_reset_tokens`, `oauth_accounts`, `analytics_events`.
- **Phase 3+ (Designed now, migrated later)**: `tracks`, `algorithms`, `algorithm_versions`, `algorithm_test_cases`, `quizzes`, `quiz_questions`, `submissions`, `execution_runs`, `user_algorithm_progress`, `user_streaks`, `bookmarks`.

---

## Entity-Relationship Diagram

```mermaid
erDiagram
    users {
        uuid id PK
        citext email UK
        varchar username UK
        varchar password_hash
        boolean is_email_verified
        boolean is_active
        int failed_login_attempts
        timestamptz locked_until
        timestamptz created_at
        timestamptz updated_at
        timestamptz deleted_at
    }

    user_profiles {
        uuid user_id PK, FK
        varchar display_name
        text bio
        varchar avatar_url
        varchar preferred_language
        jsonb preferences
        timestamptz updated_at
    }

    roles {
        uuid id PK
        varchar name UK
        varchar description
        timestamptz created_at
    }

    user_roles {
        uuid user_id PK, FK
        uuid role_id PK, FK
        timestamptz granted_at
    }

    refresh_tokens {
        uuid id PK
        uuid user_id FK
        uuid family_id
        varchar token_hash UK
        timestamptz expires_at
        timestamptz revoked_at
        uuid replaced_by_token_id FK
        varchar user_agent
        varchar ip_address
        timestamptz created_at
    }

    email_verification_tokens {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK
        timestamptz expires_at
        timestamptz used_at
        timestamptz created_at
    }

    password_reset_tokens {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK
        timestamptz expires_at
        timestamptz used_at
        timestamptz created_at
    }

    oauth_accounts {
        uuid id PK
        uuid user_id FK
        varchar provider
        varchar provider_user_id
        citext provider_email
        timestamptz created_at
        timestamptz updated_at
    }

    analytics_events {
        uuid id PK
        uuid user_id FK
        uuid anonymous_id
        varchar event_name
        jsonb properties
        timestamptz occurred_at
    }

    tracks {
        uuid id PK
        varchar slug UK
        varchar title
        text description
        int sort_order
        boolean is_published
        timestamptz created_at
    }

    algorithms {
        uuid id PK
        uuid track_id FK
        varchar slug UK
        uuid published_version_id FK
        int sort_order
        timestamptz created_at
        timestamptz updated_at
    }

    algorithm_versions {
        uuid id PK
        uuid algorithm_id FK
        int version_number
        varchar title
        varchar difficulty
        text description_md
        jsonb starter_code
        jsonb reference_code
        jsonb complexity_meta
        uuid created_by FK
        timestamptz created_at
    }

    algorithm_test_cases {
        uuid id PK
        uuid algorithm_version_id FK
        varchar label
        jsonb input_payload
        jsonb expected_output
        boolean is_sample
        int sort_order
    }

    submissions {
        uuid id PK
        uuid user_id FK
        uuid algorithm_version_id FK
        varchar language
        text source_code
        varchar status
        int passed_tests
        int total_tests
        int runtime_ms
        timestamptz created_at
    }

    execution_runs {
        uuid id PK
        uuid submission_id FK
        uuid user_id FK
        uuid anonymous_id
        varchar language
        varchar status
        int step_count
        int trace_bytes
        int duration_ms
        timestamptz created_at
    }

    user_algorithm_progress {
        uuid user_id PK, FK
        uuid algorithm_id PK, FK
        uuid last_version_id FK
        varchar status
        int attempts_count
        timestamptz first_solved_at
        timestamptz last_attempted_at
    }

    quizzes {
        uuid id PK
        uuid algorithm_version_id FK
        varchar title
        timestamptz created_at
    }

    quiz_questions {
        uuid id PK
        uuid quiz_id FK
        text prompt_md
        jsonb options
        varchar correct_option_key
        text explanation_md
        int sort_order
    }

    users ||--|| user_profiles : "has profile"
    users ||--o{ user_roles : "assigned"
    roles ||--o{ user_roles : "granted to"
    users ||--o{ refresh_tokens : "owns"
    users ||--o{ email_verification_tokens : "verifies with"
    users ||--o{ password_reset_tokens : "resets with"
    users ||--o{ oauth_accounts : "linked to"
    users ||--o{ analytics_events : "emits"

    tracks ||--o{ algorithms : "contains"
    algorithms ||--o{ algorithm_versions : "versions"
    algorithm_versions ||--o{ algorithm_test_cases : "tested by"
    algorithm_versions ||--o{ quizzes : "assessed by"
    quizzes ||--o{ quiz_questions : "includes"

    users ||--o{ submissions : "submits"
    algorithm_versions ||--o{ submissions : "evaluated against"
    submissions ||--o{ execution_runs : "triggers"
    users ||--o{ user_algorithm_progress : "tracks"
    algorithms ||--o{ user_algorithm_progress : "for"
```

---

## Content Versioning Model (`algorithms` + `algorithm_versions`)

1. **`algorithms`** is the stable anchor referenced by URLs (`/algorithms/{slug}`) and `user_algorithm_progress`.
2. **`algorithm_versions`** stores immutable snapshots (`version_number` monotonically increasing per `algorithm_id`, enforced by `UNIQUE (algorithm_id, version_number)`).
3. `algorithms.published_version_id` points to the active `algorithm_versions.id` served to students.
4. `submissions` and `quizzes` bind to `algorithm_version_id` so editing a problem or reference solution never invalidates historical student runs or divergence comparisons.
