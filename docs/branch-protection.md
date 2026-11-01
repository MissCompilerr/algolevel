# Branch Protection & Governance: `main`

The `main` branch is the production-ready source of truth. Direct commits or unreviewed pushes are strictly prohibited.

---

## 1. Branch Protection Rules for `main`

1. **Require Pull Request Reviews before Merging**:
   - At least 1 approving review from CODEOWNERS required.
   - Dismiss stale pull request approvals when new commits are pushed.
   - Require review from Code Owners.
2. **Require Status Checks to Pass before Merging**:
   - `ci-api` (Spotless, compile, unit & integration tests, coverage)
   - `ci-web` (Lint, typecheck, Vitest, build, smoke tests)
   - `ci-contract` (OpenAPI schema & generated client diff check)
   - `ci-tracer` (Tracer unit tests & schema validation)
   - Require branches to be up to date before merging.
3. **Strict Git Enforcements**:
   - **No Direct Push**: `Allow force pushes: false`, `Allow deletions: false`.
   - **Squash and Merge or Rebase**: Linear Git history preferred.
   - Signed commits recommended.

