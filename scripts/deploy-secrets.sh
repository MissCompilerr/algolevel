#!/usr/bin/env bash
set -euo pipefail

# Reads .env.deploy (never committed) and pushes secrets to GitHub via `gh secret set`
# without echoing any secret values.
#
# Usage:
#   ./scripts/deploy-secrets.sh [env_file] [github_env]
# Example:
#   ./scripts/deploy-secrets.sh .env.deploy production

ENV_FILE="${1:-.env.deploy}"
GH_ENV="${2:-production}"

if ! command -v gh >/dev/null 2>&1; then
  echo "Error: GitHub CLI (gh) is required. Run 'gh auth login' first." >&2
  exit 1
fi

if [ ! -f "$ENV_FILE" ]; then
  echo "Error: $ENV_FILE not found. Create it locally (gitignored) before running." >&2
  exit 1
fi

KEYS=(
  "NEON_DATABASE_URL"
  "UPSTASH_REDIS_URL"
  "JWT_SIGNING_KEY"
  "VERCEL_TOKEN"
  "VERCEL_ORG_ID"
  "VERCEL_PROJECT_ID"
  "RENDER_API_KEY"
  "RENDER_DEPLOY_HOOK_URL"
  "RESEND_API_KEY"
)

updated=0
for key in "${KEYS[@]}"; do
  val="$(grep -E "^${key}=" "$ENV_FILE" | head -n1 | cut -d'=' -f2- || true)"
  if [ -n "$val" ]; then
    printf '%s' "$val" | gh secret set "$key" --env "$GH_ENV"
    echo "Set secret: $key (env=$GH_ENV)"
    updated=$((updated + 1))
  fi
done

echo "Done. Updated $updated secrets in GitHub environment '$GH_ENV'."
