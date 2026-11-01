# AlgoLevel Monorepo Workspace Rules

## 1. Guiding Architectural Principles

- **Modular Monolith**: Code is organized strictly by domain modules (`auth`, `user`, `content`, `execution`, `practice`, `progress`, etc.). Modules communicate only via public service interfaces; internal entities/repositories must remain package-private.
- **Cardinal Rule (Architecture)**: **"No business logic in controllers"**. Keep controllers thin—responsible only for request validation, routing, and HTTP status code mappings. All domain logic resides in dedicated domain service classes.
- **Cardinal Rule (Security)**: **"Never expose Piston directly to the browser"**. All user code executions must be mediated, validated, rate-limited, and concurrency-capped by the Spring Boot execution gateway.
- **Type-Safe Contract**: Frontend and backend communicate exclusively through the generated typed API client in `packages/api-client` generated from SpringDoc OpenAPI 3.0.

---

## 2. Technology Stack & Directory Conventions

```
algolevel/
├── apps/
│   ├── web/            # Next.js 14 App Router, TypeScript, Tailwind CSS, shadcn/ui, TanStack Query
│   └── api/            # Spring Boot 3.3+, Java 21, Spring Modulith, PostgreSQL 16, Redis
├── packages/
│   ├── ui/             # Shared design tokens & UI components (Phase 5)
│   └── api-client/     # Generated TypeScript client (openapi-typescript + openapi-fetch)
├── services/
│   └── tracer/         # Python tracer engine (sys.settrace, safe serializer, Trace Schema v1)
├── infra/
│   ├── docker/         # Multi-stage Dockerfiles
│   └── piston/         # Self-hosted Piston execution sandbox configuration & packages
├── docs/
│   ├── adr/            # Architecture Decision Records
│   └── schemas/        # Authoritative JSON Schemas (trace.v1.json)
└── .github/workflows/  # CI/CD Workflows
```

---

## 3. Naming Conventions & Code Style

- **TypeScript / React**:
  - Components: `PascalCase.tsx`
  - Hooks: `useCamelCase.ts`
  - Utilities/Constants: `camelCase.ts`
  - Strict TypeScript: no explicit `any`, use `unknown` with type narrowing.
- **Java / Spring Boot**:
  - Classes: `PascalCase.java`
  - Methods / Variables: `camelCase`
  - DTOs / Records: immutable Java `record` preferred over mutable POJOs.
  - Package structure: `com.algolevel.<domain>.<layer>`
- **Database / Flyway**:
  - Migrations: `V<timestamp_or_version>__<snake_case_description>.sql`
  - Tables & Columns: `snake_case`

---

## 4. UI Design Tokens

- **Theme**: Dark-first by default with light theme capability using CSS variables.
- **Typography**: Inter/Geist-style sans-serif for UI, clean monospace font for code.
- **Cards & Borders**: Rounded corners (`rounded-xl`), subtle borders (`border-border`), soft glow on active focused elements.
- **Semantic Color Tokens**:
  - `green` (`--status-ok`): Current active line/step, success state, passing tests.
  - `red` (`--status-error`): Error line, runtime exception, failed validation.
  - `amber` (`--status-changed`): Value mutation pulse, warnings, step limits.
  - `blue` (`--status-action`): Primary interactive buttons (Run, Visualize, Submit).
- **Accessibility**: Full `prefers-reduced-motion` support and keyboard navigation shortcuts.
