# ADR-012: Git-First Content Storage and Database Sync Pipeline

## Status

Accepted

## Context

AlgoLevel starts with 3 core algorithms (Binary Search, BFS, Merge Sort) and plans to scale to 40+ algorithms. Building a full WYSIWYG admin CMS UI in Phase 3 would delay core learning features without adding resume or student value.

## Decision

- **Source of Truth in Git**: All algorithm definitions live as structured JSON files under `content/algorithms/<slug>.json`, validated against `docs/schemas/algorithm.v1.json`.
- **PR & Review Workflow**: New algorithms and updates are authored via pull requests, validated in CI (`pnpm validate:content` + reference tracer execution), and peer-reviewed (`reviewed_by` field).
- **Idempotent Seeding Pipeline**: The Spring Boot `content` module computes a SHA-256 hash of each JSON file and inserts/publishes a new `algorithm_version` only when the hash changes.
  - `local` profile: `ContentSeeder` runs automatically on startup.
  - `prod` / `staging` profiles: Sync is triggered manually via `POST /api/v1/admin/content/sync` (`CONTENT_EDITOR` or `ADMIN` role) so a malformed file never blocks API startup.

## Consequences

- **Positive**: Full Git history, PR code review for algorithm accuracy, CI validation before merge, and zero admin CMS maintenance burden.
- **Negative**: Non-technical editors must use Git/PRs (acceptable for a developer-built platform).
