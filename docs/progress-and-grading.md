# AlgoLevel Progress, Roadmap & Grading Engine

## 1. Progress & Unlock Model (`ADR-015`)

- **Table (`V8__progress.sql`)**: `user_level_progress` stores `(user_id | anonymous_id, level_id, algorithm_version_id, status, stars, best_score, concept_done, visualize_done, code_done, practice_done, quiz_done)`.
- **Version Attribution**: Progress remains valid even when a newer `published` `algorithm_version` is synced. The UI surfaces a `contentUpdated` notice without erasing stars.
- **Unlocks**: A level unlocks when every row in `level_prerequisites` for that level has `stars >= 1`. Downstream unlocks are recomputed on every quiz completion.
- **Guest Merge**: Guests use `algolevel_anon_id` (`X-Anon-Id`). On sign-up or login, `AuthService` publishes `GuestMergedEvent`, triggering `ProgressService.onGuestMerged` (and `merge_guest_progress` SQL function) to keep `GREATEST(stars)`, `GREATEST(best_score)`, and `OR`-ed stage flags.

## 2. Star Scoring & Quiz Integrity (`ADR-016`)

|   Stars   | Requirement (`algolevel.quiz.*`)                                           |
| :-------: | :------------------------------------------------------------------------- |
|  **1 ★**  | Quiz score `>= 70%` (`oneStarMinScore`)                                    |
| **2 ★★**  | Quiz score `>= 85%` (`twoStarMinScore`)                                    |
| **3 ★★★** | Quiz score `== 100%` (`threeStarMinScore`) **and** `practice_done == true` |

> **Note (Phase 5 → Phase 7)**: Because the server-graded Practice Judge is built in **Phase 7**, `practice_done` is not automatically awarded by coding submissions yet. Maximum reachable stars through quizzes alone in Phase 5 is **2 stars**; 3 stars become reachable once Phase 7 Practice Judge is complete.

### Anti-Cheat & Resilience

- **Zero Answer Leakage**: `POST /api/v1/quizzes/{algorithmSlug}/attempts` shuffles both questions and options, persists the permutation in `quiz_attempts`, and omits `correctOptionKey` and `explanation`.
- **Server-Side Grading & Expiry**: `POST /api/v1/quizzes/attempts/{id}/submit` enforces ownership, `20`-minute TTL (`410 GONE` if expired), idempotent submit (`alreadySubmitted: true` on double-click), retry cooldown, and rate limiting.
- **Monotonic Stars**: Retrying with a lower score never reduces `stars` or `best_score`.
- **Spaced Repetition Seed**: Incorrect answers increment `missed_questions` (`miss_count`, `last_missed_at`).
