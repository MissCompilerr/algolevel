# Controlled Study Protocol (Pre-Registered Analysis Plan)

- **Effective / Freeze Date**: 2026-12-09 (matches `docs/metrics-log.md`)
- **Research Question (`ADR-023`)**: Do students reach a passing quiz score (`>= 70%`) faster using AlgoLevel (Group B) than using a standard text/reference resource (Group A)?
- **Algorithms**: `binary-search` (array-based) and `merge-sort` (recursion-based).

## 1. Groups & Control Fairness
- **Group A (Control)**: Clean, structured reference guide (algorithm preconditions, complexity, edge cases, and step-by-step pseudocode) rendered in a distraction-free card at `/study`. It teaches the exact same concepts tested in the quiz without interactive step animation.
- **Group B (Platform)**: AlgoLevel interactive visualizer, step-through controls, code panel, and notes (`/algorithms/{slug}`).

## 2. Assignment, Metrics & Rules
- **Enrollment**: Single-use invite codes (`STUDY-XXXX-XXXX`) at `/study`, explicit informed consent (`v1.0`), then `4`-question pre-quiz (`binary-search` + `merge-sort`).
- **Stratified Randomization**: Balanced random assignment across pre-quiz score strata (`0–50%`, `51–100%`) computed server-side.
- **Primary Metric**: `time_to_pass_seconds` measured by the server clock from `started_at` ("Start learning") to `passed_at` (first quiz attempt `>= 70%`).
- **Secondary Metrics**: `first_attempt_score`, `attempts_count` (max `3`), and post-quiz `1–5` confidence rating.
- **Exclusions**: Sessions idle `> 60` minutes are marked `ABANDONED` and excluded from `time_to_pass_seconds` comparisons (completion rate is reported separately).
- **Pre-Registered Statistical Plan**:
  - Report median and IQR per group, median difference with `1,000`-resample `95%` bootstrap CI, and two-sided Mann-Whitney U test.
  - Display `"n is too small to conclude"` whenever either group has `n < 10` completed sessions.
  - Quiz questions, pass score (`70%`), and timing logic are frozen after `2026-12-09`.
