# Secrets Management & GitHub Environments Strategy

AlgoLevel enforces a zero-trust credential hygiene policy. Plaintext credentials must never be committed to git repositories or container images under any circumstances.

---

## 1. Secrets Policy by Environment

### Local Development

- Secrets are stored in local `.env` files (ignored in `.gitignore`).
- Templates with safe non-sensitive defaults are maintained in `.env.example`, `apps/api/.env.example`, and `apps/web/.env.example`.
- Pre-commit scanning (`gitleaks`) prevents accidentally committing private keys, passwords, or tokens.

### Staging & Production

- All application secrets must be loaded at container runtime from an enterprise secret store:
  - **AWS Secrets Manager** / **AWS Parameter Store**
  - **GCP Secret Manager**
  - **HashiCorp Vault**
- Values are injected dynamically into environment variables via container orchestration (ECS / Kubernetes / Cloud Run) task definitions.

---

## 2. GitHub Environments & Repository Secrets

The GitHub repository configures three distinct environment scopes:

### Environment: `staging`

- **Deployment Protection**: Review required before triggering deployment to staging.
- **Required Secrets**:
  - `STAGING_DB_PASSWORD`: Managed staging PostgreSQL master password.
  - `STAGING_REDIS_AUTH`: Redis authentication token.
  - `STAGING_JWT_SECRET`: 512-bit HMAC secret for staging tokens.
  - `STAGING_SENTRY_DSN`: Sentry project DSN for staging errors.
  - `STAGING_SES_API_KEY`: Mail dispatcher API key.

### Environment: `prod`

- **Deployment Protection**: Mandatory 2-person approval from security/lead codeowners, branch restricted to `refs/heads/main` and release tags `v*`.
- **Required Secrets**:
  - `PROD_DB_PASSWORD`: Multi-AZ production database credentials.
  - `PROD_REDIS_AUTH`: Production cache authentication token.
  - `PROD_JWT_SECRET`: 512-bit HMAC secret for production tokens.
  - `PROD_SENTRY_DSN`: Sentry production DSN.
  - `PROD_SES_API_KEY`: Production transactional mailer key.
