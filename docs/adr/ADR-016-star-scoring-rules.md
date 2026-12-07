# ADR-016: Configurable Star Scoring & Quiz Integrity Rules

- **Status**: Accepted
- **Date**: 2026-12-04
- **Phase**: Phase 5 (Level Map, Roadmap, Quizzes & Grading)

## Context

Stars (`0`–`3`) drive both level unlocks (`stars >= 1`) and mastery incentives (`3` stars), and quizzes must prevent answer leakage, double-submit inflation, and brute-force retries.

## Decision

1. **Configurable Star Rules (`algolevel.quiz.*` properties)**:
   - `1` star: quiz score `>= 70%` (`oneStarMinScore = 70`)
   - `2` stars: quiz score `>= 85%` (`twoStarMinScore = 85`)
   - `3` stars: quiz score `== 100%` (`threeStarMinScore = 100`) **and** at least one **`SERVER_VERIFIED`** practice problem solved (`practice_done = true` with `verification_level = SERVER_VERIFIED`; `SELF_VERIFIED` browser solves complete the Practice stage for progression but do **not** award the 3rd star or XP — see `ADR-020`).
   - **Monotonic Stars**: Retrying a quiz with a lower score never decreases `stars` or `best_score` on `user_level_progress`.
2. **Server-Side Grading & Anti-Cheat**:
   - `POST /api/v1/quizzes/{algorithmSlug}/attempts` shuffles question order and per-question option order on the server, stores the permutation in `quiz_attempts`, and returns **zero** `correct_option_key` or `explanation` fields.
   - Only `POST /api/v1/quizzes/attempts/{id}/submit` grades answers on the server and returns the score, stars, correct answers, and explanations.
   - Attempts expire after `20` minutes (`attemptTtlMinutes = 20`), at most **one** `ACTIVE` attempt is allowed per user/guest and algorithm (enforced by partial unique index), retries enforce a configurable cooldown, and `submit` is idempotent so double-clicks cannot grade or record twice.

## Consequences

- Thresholds can be tuned in `application.yml` without database migrations.
- Correct answers are never exposed in client network payloads prior to submission.
