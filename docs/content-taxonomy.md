# AlgoLevel Content Taxonomy & Progression Rules

## 1. Worlds

| Slug  | Title                           | Focus                                                                                  |
| ----- | ------------------------------- | -------------------------------------------------------------------------------------- |
| `dsa` | Data Structures & Algorithms    | Searching, sorting, trees, graphs, and core problem-solving patterns                   |
| `daa` | Design & Analysis of Algorithms | Divide-and-conquer, dynamic programming, greedy, backtracking, and recurrence analysis |

---

## 2. Levels & Prerequisites

- Each **World** contains an ordered sequence of **Levels** (`levels` table: `world_id`, `algorithm_id`, `slug`, `title`, `sort_order`).
- **Prerequisites** (`level_prerequisites`): A level may require one or more prior levels to be completed before unlocking (e.g., `binary-search` → `bfs` in `dsa`). Entry levels have zero prerequisites and start unlocked.
- **Phase 3 Initial Map**:
  - `dsa`: Level 1 `binary-search` (no prerequisites) → Level 2 `bfs` (prerequisite: `binary-search`).
  - `daa`: Level 1 `merge-sort` (no prerequisites).

---

## 3. Star-Scoring Rule (0–3 Stars per Level)

Used by the Mastery Map (Phase 5+) to score each completed level:

- **1 Star**: Completed the interactive walkthrough / visualization and passed the basic quiz (`>= 60%` score).
- **2 Stars**: Passed the quiz with `>= 80%` AND solved at least 1 practice problem for the algorithm.
- **3 Stars**: Passed the quiz with `>= 80%` AND solved all practice problems for the algorithm with zero divergence/test failures.
