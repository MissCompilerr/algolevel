# ADR-015: Progress, Roadmap Stages, Unlock & Guest Merge Model

- **Status**: Accepted
- **Date**: 2026-12-04
- **Phase**: Phase 5 (Level Map, Roadmap, Quizzes & Grading)

## Context

AlgoLevel tracks each learner's progress across worlds (`DSA`, `DAA`), levels, and the 5-stage per-algorithm roadmap (`Concept -> Visualize -> Code -> Practice -> Quiz`) while supporting frictionless guest exploration before sign-up.

## Decision

1. **Version-Attributed Progress (`user_level_progress`)**:
   - Each progress row belongs to `(user_id, level_id)` or `(anonymous_id, level_id)` (never both) and stores the `algorithm_version_id` on which the best result was earned (`ADR-011`).
   - Individual boolean flags track roadmap stages: `concept_done`, `visualize_done`, `code_done`, `practice_done`, `quiz_done`.
   - When a newer `PUBLISHED` `algorithm_version` exists, previously earned stars and completion remain valid; the API surfaces a `contentUpdated` hint so the learner can optionally revisit updated material.
2. **Unlock Rules (`level_prerequisites`)**:
   - A level with zero prerequisites (e.g., level 1 in `DSA`) is `UNLOCKED` by default for both guests and signed-in users.
   - Any level with prerequisites unlocks automatically when **every** prerequisite level has `stars >= 1`.
   - When stars change after a quiz submission, downstream dependent levels are recomputed immediately.
   - Placeholder `"Coming soon"` nodes are supported on the map so worlds feel complete while algorithms 4–40+ are added.
3. **Guest Behaviour & Merge-on-Sign-Up**:
   - Guests (identified by `algolevel_anon_id`) can open the map, complete level 1, take quizzes, and earn stars.
   - On sign-up or login, `merge_guest_progress(anonymous_id, user_id)` merges guest progress into the authenticated account, keeping the **better** `stars`, `best_score`, and union (`OR`) of completed stages per level.

## Consequences

- Guests experience zero sign-up friction on the first level while never losing earned stars upon creating an account.
- Content updates never wipe out student achievements.
