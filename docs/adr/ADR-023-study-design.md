# ADR-023: Controlled Study Design

- **Status**: Accepted
- **Date**: 2026-12-09
- **Context**: We want to evaluate whether AlgoLevel's interactive visualizer + guided roadmap helps students reach quiz mastery faster than a standard text/reference resource.

## Decision

1. **Research Question**: Do students reach a passing quiz score (`>= 70%`) faster using AlgoLevel (Group B) than using a fixed standard reference resource (Group A)?
2. **Algorithms**: `binary-search` (array-based) and `merge-sort` (recursion-based).
3. **Randomization**:
   - Participants join via single-use invite codes at `/study` (no open signup or email required).
   - After explicit consent, participants complete a short `4`-question pre-quiz (`binary-search` + `merge-sort`, answers verified server-side).
   - The server assigns `Group A` (control) or `Group B` (platform) using **stratified randomization** across pre-quiz score strata (`0–50%`, `51–100%`) to keep baseline knowledge balanced.
4. **Protocol & Timing**:
   - Both groups click **Start learning** (server records `started_at`), study their assigned material (Group A: curated reference article/video notes; Group B: AlgoLevel visualizer + code + notes), click **Ready for the quiz**, and take the same timed quiz in study mode.
   - **Primary Metric**: `time_to_pass_seconds` measured server-side from `started_at` to `passed_at` (first attempt `>= 70%`, max `3` attempts; idle abandonment marks `ABANDONED`, not failed).
   - **Secondary Metrics**: `first_attempt_score`, `attempts_count`, and post-quiz `1–5` confidence rating.
5. **Statistical Plan**: Report median, IQR, median difference with bootstrap CI, and Mann-Whitney U test; show an explicit `"n is too small to conclude (n < 10 per group)"` notice below threshold.

## Consequences

- Instrument logic (pre-quiz, pass threshold `70%`, timing) is frozen prior to recruitment in `docs/metrics-log.md`.
