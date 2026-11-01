# ADR-002: Piston Container Sandbox for Code Execution

## Status

Accepted

## Context

AlgoLevel requires running untrusted user-submitted code in multiple programming languages (Python, Java, C++) safely, with resource caps (CPU, memory, execution timeouts) and network isolation.

## Decision

We self-host **Piston** inside a dedicated container:

- Piston is placed on an isolated internal Docker bridge network (`internal-sandbox`).
- **Cardinal Rule**: The browser is never allowed direct access to Piston. All execution requests route through the Spring Boot gateway (`apps/api`), which enforces authentication, payload size caps, rate limiting, and concurrency limits (via Semaphores).
- Runtimes are pre-installed into Piston via its package API: Python 3.9+, Java 15+, and GCC 10.2+.

## Consequences

- **Positive**: Hard OS-level sandboxing (cgroups, restricted root filesystem, disabled outbound sockets), multi-language capability out of the box, zero recurring third-party execution API fees.
- **Negative**: Requires container privileges (`privileged: true`) for Linux cgroup initialization on the host. Documented in local development instructions for WSL2/Windows.
