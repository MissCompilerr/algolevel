#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${1:-http://localhost:2000}"

echo "==> Checking Piston at ${BASE_URL}..."
until curl -sf "${BASE_URL}/api/v2/runtimes" > /dev/null; do
    echo "Waiting for Piston to come online..."
    sleep 2
done

echo "==> Fetching package repository list..."
ALL_PACKAGES=$(curl -sf "${BASE_URL}/api/v2/packages")

PACKAGES=("python" "java" "gcc")

for PKG in "${PACKAGES[@]}"; do
    TARGET_VER=$(echo "${ALL_PACKAGES}" | grep -o "{\"language\":\"${PKG}\",\"version\":\"[^\"]*\"" | head -n1 | sed -E 's/.*"version":"([^"]*)".*/\1/' || true)
    if [ -z "${TARGET_VER}" ]; then
        echo "WARNING: Could not find package ${PKG} in remote repository"
        continue
    fi
    echo "==> Installing ${PKG} (${TARGET_VER})..."
    curl -s -X POST "${BASE_URL}/api/v2/packages" \
        -H "Content-Type: application/json" \
        -d "{\"language\":\"${PKG}\",\"version\":\"${TARGET_VER}\"}" || true
    echo ""
done

echo "==> Currently installed runtimes:"
curl -s "${BASE_URL}/api/v2/runtimes"
echo ""

