## Summary of Changes

<!-- Briefly describe the purpose and motivation of this pull request -->

## Type of Change

- [ ] `feat`: New user-facing feature or API endpoint
- [ ] `fix`: Bug fix
- [ ] `docs`: Documentation updates
- [ ] `style`: Formatting, missing semicolons, or code style
- [ ] `refactor`: Refactoring without behavior change
- [ ] `test`: Added or updated automated tests
- [ ] `chore`: Tooling, dependencies, or configuration

## Affected Packages / Apps

- [ ] `apps/web` (Next.js)
- [ ] `apps/api` (Spring Boot)
- [ ] `packages/api-client`
- [ ] `packages/ui`
- [ ] `services/tracer`
- [ ] `infra/` or root tooling

## Checklist

- [ ] Follows the Conventional Commits format (`type(scope): subject`).
- [ ] Added or updated unit/integration tests covering changes.
- [ ] Run `make lint` and `make test` locally with zero failures.
- [ ] If API endpoints or DTOs changed, regenerated client via `pnpm gen:api`.
- [ ] Adheres to workspace rules (_no business logic in controllers_, _Piston never exposed to browser_).
- [ ] Database migrations are backward-compatible for at least one release (no destructive drops on live columns).
- [ ] Rollback plan verified (Render previous build / Vercel promote / forward-fix SQL).
