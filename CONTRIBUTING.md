# Contributing to AlgoLevel

Thank you for contributing to AlgoLevel! Please review the guidelines below to keep our codebase clean, maintainable, and robust.

---

## 1. Branching Strategy: Trunk-Based Development

We use **Trunk-Based Development** with short-lived feature branches:

- **`main`** is the single source of truth and protected branch.
- No direct commits are permitted to `main`.
- All changes must arrive via a Pull Request (PR) merged into `main`.
- Feature branches should be short-lived (1–2 days max) and named using the format:
  - `feat/<short-description>`
  - `fix/<short-description>`
  - `chore/<short-description>`
  - `docs/<short-description>`

---

## 2. Commit Message Guidelines (Conventional Commits)

Commit messages must adhere to the [Conventional Commits](https://www.conventionalcommits.org/) standard. This is enforced by `commitlint`:

```
<type>(<scope>): <subject>

[optional body]

[optional footer(s)]
```

### Supported Types:

- `feat`: New feature or user-facing capability
- `fix`: Bug fix
- `docs`: Documentation updates only
- `style`: Formatting, missing semicolons, no code changes
- `refactor`: Refactoring code without changing behavior or tests
- `perf`: Performance improvement
- `test`: Adding or updating test cases
- `chore`: Build tooling, dependency bumps, or maintenance

_Example_:
`feat(api): add request id filter for mdc logging`

---

## 3. Pull Request Requirements

Before opening a PR:

1. Ensure all local tests pass: `make test`
2. Ensure linting and typechecking pass: `make lint`
3. Ensure OpenAPI client is synchronized: `pnpm gen:api` (CI will fail if there is a diff)
4. Ensure your PR description follows `.github/pull_request_template.md`

All CI checks must be green before merging. At least one approving review is required.
