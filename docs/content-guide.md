# AlgoLevel Content Authoring Guide (Algorithms 4–40+)

Content lives in Git under `content/algorithms/<slug>.json` (see `ADR-012`) and is validated against `docs/schemas/algorithm.v1.json`.

## 1. Adding a New Algorithm

1. Choose a kebab-case `slug` (for example, `dijkstra`, `quick-sort`, `topological-sort`).
2. Create `content/algorithms/<slug>.json` matching `docs/schemas/algorithm.v1.json`.
3. Pick the world:
   - `dsa`: Core data structures & traversal/search algorithms (`array`, `graph`).
   - `daa`: Algorithm design paradigms & recurrences (`recursion-tree`, `dp-table`, etc.; v1 supports `array`, `graph`, `recursion-tree`).
4. Populate all required sections:
   - `identity`: `slug`, `title`, `world`, `category`, `difficulty`, `tags`, `prerequisites`, `order`.
   - `concept`: `summary`, `intuition`, `real_world_uses`, `complexity` (`best`, `average`, `worst`, `space`, optional `recurrence`), `common_mistakes`.
   - `visualization`: `renderer`, `default_input`, `input_constraints`, `legend`.
   - `code`: complete, compilable implementations for `python`, `java`, and `cpp`, each with `line_explanations` and `line_map`.
   - `reference`: Python reference function, `semantic_state_vars`, and at least 5 `test_inputs` with `expected_output`.
   - `learn_in_languages`: standard-library idioms and language-specific gotchas for `python`, `java`, and `cpp`.
   - `quiz`: **at least 8** questions (`easy`, `medium`, `hard`), each with `correct_option_key` matching one of `options[].key` and a clear `explanation`.
   - `practice`: 2–3 practice problems with `starter_code` (`python`, `java`, `cpp`), `hints`, and public + hidden `test_cases`.

## 2. Authoring Checklist

- [ ] `pnpm validate:content -- --require-non-empty` passes with zero errors.
- [ ] `python3 scripts/run-reference-tracer.py` passes all `test_inputs` and observes `semantic_state_vars`.
- [ ] Java and C++ `code.*.source` compile and match Python outputs on all `test_inputs`.
- [ ] `quiz` has >= 8 questions and zero answer keys leak in `GET /api/v1/algorithms/{slug}/quiz`.
- [ ] A peer/human reviewer has verified explanations, edge cases, and quiz answers, and recorded their handle in `reviewed_by`.

## 3. Versioning & Review Rule

- Published `algorithm_versions` rows are **immutable** (`ADR-011`, enforced by PostgreSQL trigger `trg_algorithm_versions_immutable`).
- Editing a JSON file in Git computes a new SHA-256 `content_hash`; running `ContentSyncService` creates a new `algorithm_version` (`version_number + 1`) and promotes it to `PUBLISHED`, preserving historical user progress against the version ID it was earned on.
- Never merge a new algorithm PR with `"reviewed_by": null` without a human review pass.
