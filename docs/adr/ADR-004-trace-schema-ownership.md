# ADR-004: Centralized Ownership of Trace Schema v1

## Status

Accepted

## Context

Code visualization requires a line-by-line execution trace containing steps, call frames, local variables, stdout, and error details. We need a single, authoritative schema contract shared between the Python tracer, backend orchestrator, and Next.js visualizer.

## Decision

We define **Trace Schema v1** as an authoritative JSON Schema located at `docs/schemas/trace.v1.json`:

- The Python tracer harness in `services/tracer` validates its trace JSON output against this schema using automated tests.
- Frontend visualization components consume TypeScript types generated or validated against this canonical contract.
- Future visualizers (for Java/C++ in Phase 32) will adhere to the same Trace Schema v1 contract.

## Consequences

- **Positive**: Strict contract guarantees, preventing regressions where a tracer modification breaks frontend visualizer rendering.
- **Negative**: Changes to trace format require formal version bumps (v1 -> v2) and migration updates across both tracer and visualizer.
