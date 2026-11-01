# ADR-001: Modular Monolith Architecture for Backend

## Status

Accepted

## Context

AlgoLevel requires multiple functional domains (authentication, user profile, content, practice drills, quiz, code execution, engagement, notifications). We need to determine the backend architectural pattern: a distributed microservices setup vs. a modular monolith.

## Decision

We choose a **Modular Monolith** using Spring Boot 3 and Java 21, organized by business domains:

- Package structure: `com.algolevel.<domain>` (e.g. `auth`, `user`, `content`, `execution`, `practice`, etc.)
- Domain modules communicate strictly through public domain service interfaces; internal entities and repository implementations are package-private.
- Module boundaries are statically enforced via **Spring Modulith** or **ArchUnit** tests in CI.

## Consequences

- **Positive**: Single deployable artifact, simplified CI/CD, in-memory function calls with no network latency between domains, transactional integrity without distributed transactions.
- **Negative**: Requires strict discipline to prevent cyclic module dependencies, which is mitigated via automated ArchUnit rules that fail the build on illegal imports.
