# ADR-020: Practice Verification Levels (`SERVER_VERIFIED` vs. `SELF_VERIFIED`)

- **Status**: Accepted
- **Date**: 2026-12-06
- **Phase**: Phase 7 (Practice Problems & Judging)

## Context

Because production (`judging.enabled = false`) runs sample tests in the browser (Pyodide) rather than judging hidden tests on a trusted server, a client could forge a `"samples passed"` request. At the same time, learners in production still need a way to complete the `Practice` stage of an algorithm's roadmap.

## Decision

Store an explicit `verification_level` (`VerificationLevel`) on `submissions` and `problem_status`:

1. **`SERVER_VERIFIED`**:
   - Awarded only when hidden tests pass on the server via `ExecutionPort` (`judging.enabled = true`).
   - Completes the roadmap `Practice` stage.
   - **Counts** for XP, leaderboard credit, and the `3`-star mastery rule (`ADR-016`).
2. **`SELF_VERIFIED`**:
   - Recorded via `POST /api/v1/practice/problems/{id}/self-verify` when the browser reports all sample tests passed (`judging.enabled = false`).
   - Server validates code size and rate limit, and stores `SELF_VERIFIED` with `counts_for_xp = false` (re-checks nothing).
   - Completes the roadmap `Practice` stage so learners can progress in production.
   - **Does NOT count** for XP, leaderboard credit, or the `3`-star mastery rule.
3. **Progression & Anti-Abuse**:
   - `SELF_VERIFIED` attempts that never pass count as failed attempts toward hint/solution unlock thresholds.
   - UI clearly badges `Server-Verified` vs `Self-Verified` and notes that self-verified solves do not earn XP.

## Consequences

- Learners on the free production stack can complete the full `Concept -> Visualize -> Code -> Practice -> Quiz` roadmap.
- XP, leaderboards, and `3`-star mastery remain backed by server-side hidden-test judging, and hidden tests never reach the client in API responses (`3` stars need server judging, so production with `judging.enabled = false` caps at `2` stars).
