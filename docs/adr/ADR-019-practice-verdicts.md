# ADR-019: Practice Submission Verdicts & Error Mapping

- **Status**: Accepted
- **Date**: 2026-12-06
- **Phase**: Phase 7 (Practice Problems & Judging)

## Context

Practice submissions execute across multiple languages (`python`, `java`, `cpp`) and multiple adapters (`PistonAdapter`, `NoopAdapter`, future hosted executors). The platform needs one canonical, adapter-independent verdict taxonomy for persistence, API responses, and UI rendering.

## Decision

Every backend judging run maps to one of six canonical verdicts (`SubmissionVerdict`):

1. **`ACCEPTED`**: All sample and hidden test cases compiled, finished within limits, and matched expected output (trimmed whitespace, or optional custom checker for multi-answer problems).
2. **`WRONG_ANSWER`**: Execution succeeded without runtime/compile errors, but at least one test case output did not match expected output.
3. **`TIME_LIMIT`**: At least one test case exceeded the per-test execution timeout (or executor wall/CPU limit).
4. **`RUNTIME_ERROR`**: Compilation succeeded (if applicable), but execution exited non-zero or raised an unhandled runtime exception/signal (including memory/output cap violations).
5. **`COMPILE_ERROR`**: Source failed compilation (Java/C++) or syntax pre-check; judging stops immediately without running test cases.
6. **`JUDGE_UNAVAILABLE`**: `judging.enabled` is `false`, `NoopAdapter` is active, or the executor circuit breaker is open / unreachable. No submission row is stored when `judging.enabled` is `false`.

### Response Disclosure Rules

- For **hidden tests**, responses return only per-test pass/fail status (`verdict`, `runtimeMs`) and aggregate counts — **never** hidden inputs or expected outputs.
- When a **sample test** fails, the response may include the first failing sample test's `input`, `expectedOutput`, and `actualOutput`.

## Consequences

- UI components and analytics events (`problem_submitted`, `problem_solved`) consume a single stable enum regardless of language or executor adapter.
- Hidden test inputs and expected outputs remain strictly server-side.
