#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${1:-http://localhost:2000}"

# Pinned minimum/preferred modern runtime versions from Piston's package index:
# - python 3.10.0+ (supports match/case, union type hints X | Y)
# - java 15.0.2+ (latest in upstream Piston repo; supports text blocks & preview records)
# - gcc 10.2.0+ (supports C++20)
PINNED_PYTHON="${PISTON_PYTHON_VERSION:-3.10.0}"
PINNED_JAVA="${PISTON_JAVA_VERSION:-15.0.2}"
PINNED_GCC="${PISTON_GCC_VERSION:-10.2.0}"

echo "==> Checking Piston at ${BASE_URL}..."
until curl -sf "${BASE_URL}/api/v2/runtimes" > /dev/null; do
    echo "Waiting for Piston to come online..."
    sleep 2
done

echo "==> Fetching package repository list..."
ALL_PACKAGES=$(curl -sf "${BASE_URL}/api/v2/packages")

install_pkg() {
    local PKG="$1"
    local PINNED="$2"
    local TARGET_VER=""

    # Prefer pinned version if present in package index, otherwise select latest (tail -n1 after sort -V)
    if echo "${ALL_PACKAGES}" | grep -q "\"language\":\"${PKG}\",\"language_version\":\"${PINNED}\""; then
        TARGET_VER="${PINNED}"
    else
        TARGET_VER=$(echo "${ALL_PACKAGES}" \
            | grep -o "\"language\":\"${PKG}\",\"language_version\":\"[^\"]*\"" \
            | sed -E 's/.*"language_version":"([^"]*)".*/\1/' \
            | sort -V \
            | tail -n1 || true)
    fi

    if [ -z "${TARGET_VER}" ]; then
        echo "WARNING: Could not find package ${PKG} in remote repository"
        return 0
    fi

    echo "==> Installing ${PKG} (${TARGET_VER})..."
    curl -s -X POST "${BASE_URL}/api/v2/packages" \
        -H "Content-Type: application/json" \
        -d "{\"language\":\"${PKG}\",\"version\":\"${TARGET_VER}\"}" || true
    echo ""
}

install_pkg "python" "${PINNED_PYTHON}"
install_pkg "java" "${PINNED_JAVA}"
install_pkg "gcc" "${PINNED_GCC}"

echo "==> Currently installed runtimes:"
curl -s "${BASE_URL}/api/v2/runtimes"
echo ""
