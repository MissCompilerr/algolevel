# Branch Protection & Governance: `main`

The `main` branch is the production-ready source of truth. Direct commits or unreviewed pushes are strictly prohibited.

---

## 1. Branch Protection Rules for `main`

1. **Require Pull Request Reviews before Merging**:
   - At least 1 approving review from CODEOWNERS required.
   - Dismiss stale pull request approvals when new commits are pushed.
   - Require review from Code Owners.
2. **Require Status Checks to Pass before Merging (Strictly Enforced)**:
   - `Backend Test, Lint & Coverage` (`.github/workflows/ci-api.yml`)
   - `Frontend Quality, Tests & E2E` (`.github/workflows/ci-web.yml`)
   - `Verify OpenAPI Spec Sync` (`.github/workflows/ci-contract.yml`)
   - `Pytest & Trace Schema Validation` (`.github/workflows/ci-tracer.yml`)
   - `Build & Push Multi-Stage Images` (`.github/workflows/docker-build.yml`)
   - `CodeQL Analysis` (`.github/workflows/codeql.yml`)
   - `Dependency Review` (`.github/workflows/dependency-review.yml`)
   - `Gitleaks` (`.github/workflows/gitleaks.yml`)
   - `Trivy Security Scan` (`.github/workflows/trivy.yml`)
   - Require branches to be up to date before merging (`strict: true`).
3. **Strict Git Enforcements**:
   - **No Direct Push**: `Allow force pushes: false`, `Allow deletions: false`.
   - **Squash and Merge or Rebase**: Linear Git history preferred.
   - Signed commits recommended.
