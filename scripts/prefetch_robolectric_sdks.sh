#!/usr/bin/env bash
set -euo pipefail

# Deterministic prefetch and SHA-512 integrity validation for Robolectric runtime SDK artifacts.
# Ensures CI caches validated API 34 & API 36 android-all-instrumented artifacts under the local
# Maven repository (~/.m2/repository) without aggressive HTTP 429 retries or silent failures.

REPO_URL="${ROBOLECTRIC_REPO_URL:-https://repo.maven.apache.org/maven2}"
M2_REPO="${M2_REPO:-$HOME/.m2/repository}"
GROUP_PATH="org/robolectric/android-all-instrumented"
VERIFY_ONLY=0

# Versions resolved by Robolectric 4.16.1 for @Config(sdk = [34]) and @Config(sdk = [36]).
DEFAULT_VERSIONS=(
  "14-robolectric-10818077-i7"
  "16-robolectric-13921718-i7"
)
VERSIONS=()

usage() {
  cat <<'EOF'
Usage: scripts/prefetch_robolectric_sdks.sh [options] [version ...]

Options:
  --verify-only         Verify already-cached artifacts only; fail if any file is missing/corrupt.
  --repo-url <url>      HTTPS Maven repository URL (default: https://repo.maven.apache.org/maven2).
  --m2-repo <path>      Local Maven repository path (default: $HOME/.m2/repository).
  -h, --help            Show this help text.
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --verify-only)
      VERIFY_ONLY=1
      shift
      ;;
    --repo-url)
      if [[ $# -lt 2 ]]; then
        echo "ERROR: --repo-url requires a value." >&2
        exit 2
      fi
      REPO_URL="$2"
      shift 2
      ;;
    --m2-repo)
      if [[ $# -lt 2 ]]; then
        echo "ERROR: --m2-repo requires a value." >&2
        exit 2
      fi
      M2_REPO="$2"
      shift 2
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    -*)
      echo "ERROR: Unknown option: $1" >&2
      usage >&2
      exit 2
      ;;
    *)
      VERSIONS+=("$1")
      shift
      ;;
  esac
done

if [[ ${#VERSIONS[@]} -eq 0 ]]; then
  VERSIONS=("${DEFAULT_VERSIONS[@]}")
fi

REPO_URL="${REPO_URL%/}"
if [[ "$REPO_URL" != https://* ]]; then
  echo "ERROR: Refusing non-HTTPS Robolectric repository URL: $REPO_URL" >&2
  exit 2
fi

TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

compute_sha512() {
  local file="$1"
  if command -v sha512sum >/dev/null 2>&1; then
    sha512sum "$file" | awk '{print tolower($1)}'
  elif command -v shasum >/dev/null 2>&1; then
    shasum -a 512 "$file" | awk '{print tolower($1)}'
  else
    echo "ERROR: Neither sha512sum nor shasum is available." >&2
    exit 1
  fi
}

extract_expected_sha512() {
  local sha_file="$1"
  awk '{print tolower($1); exit}' "$sha_file" | tr -d '\r\n '
}

validate_artifact_pair() {
  local dir="$1"
  local base="$2"
  local ext="$3"
  local data_file="$dir/${base}.${ext}"
  local sha_file="$dir/${base}.${ext}.sha512"

  if [[ ! -s "$data_file" || ! -s "$sha_file" ]]; then
    return 1
  fi

  local expected actual
  expected="$(extract_expected_sha512 "$sha_file")"
  if [[ ! "$expected" =~ ^[0-9a-f]{128}$ ]]; then
    echo "WARN: Invalid SHA-512 checksum format in $sha_file" >&2
    return 1
  fi

  actual="$(compute_sha512 "$data_file")"
  if [[ "$actual" != "$expected" ]]; then
    echo "WARN: SHA-512 mismatch for $data_file (expected $expected, got $actual)" >&2
    return 1
  fi
  return 0
}

download_file() {
  local url="$1"
  local dest="$2"
  local headers_file="$TMP_DIR/headers.txt"
  local http_code

  rm -f "$headers_file"
  http_code="$(curl \
    --silent \
    --show-error \
    --location \
    --connect-timeout 20 \
    --max-time 180 \
    --dump-header "$headers_file" \
    --output "$dest" \
    --write-out '%{http_code}' \
    "$url")" || {
      echo "ERROR: Network download failed for $url" >&2
      exit 1
    }

  if [[ "$http_code" == "429" ]]; then
    local retry_after
    retry_after="$(grep -i '^retry-after:' "$headers_file" 2>/dev/null | head -n1 | tr -d '\r' || true)"
    echo "ERROR: Maven repository returned HTTP 429 (rate limited) for $url." >&2
    if [[ -n "$retry_after" ]]; then
      echo "ERROR: Server header: $retry_after" >&2
    fi
    echo "ERROR: Aborting without blind retries to respect rate limits. Check cache configuration or wait before re-running." >&2
    exit 1
  fi

  if [[ "$http_code" != "200" ]]; then
    echo "ERROR: Maven repository returned HTTP $http_code for $url" >&2
    exit 1
  fi

  if [[ ! -s "$dest" ]]; then
    echo "ERROR: Downloaded file is empty: $url" >&2
    exit 1
  fi
}

prefetch_version() {
  local version="$1"
  if [[ ! "$version" =~ ^[A-Za-z0-9._-]+$ ]]; then
    echo "ERROR: Refusing invalid artifact version string: $version" >&2
    exit 2
  fi

  local base="android-all-instrumented-${version}"
  local target_dir="${M2_REPO}/${GROUP_PATH}/${version}"

  if validate_artifact_pair "$target_dir" "$base" "pom" && \
     validate_artifact_pair "$target_dir" "$base" "jar"; then
    echo "CACHE HIT (SHA-512 OK): org.robolectric:android-all-instrumented:${version}"
    return 0
  fi

  if [[ "$VERIFY_ONLY" -eq 1 ]]; then
    echo "ERROR: Missing or invalid cached Robolectric SDK artifact: org.robolectric:android-all-instrumented:${version} in $target_dir" >&2
    exit 1
  fi

  echo "DOWNLOADING: org.robolectric:android-all-instrumented:${version} from ${REPO_URL}"
  local stage_dir="${TMP_DIR}/${version}"
  mkdir -p "$stage_dir" "$target_dir"

  local remote_base="${REPO_URL}/${GROUP_PATH}/${version}/${base}"
  for file in "${base}.pom.sha512" "${base}.pom" "${base}.jar.sha512" "${base}.jar"; do
    download_file "${remote_base}/${file}" "${stage_dir}/${file}"
  done

  if ! validate_artifact_pair "$stage_dir" "$base" "pom"; then
    echo "ERROR: Downloaded POM failed SHA-512 validation for ${version}" >&2
    exit 1
  fi
  if ! validate_artifact_pair "$stage_dir" "$base" "jar"; then
    echo "ERROR: Downloaded JAR failed SHA-512 validation for ${version}" >&2
    exit 1
  fi

  # Atomically move validated artifacts into the local Maven repository directory.
  for file in "${base}.pom.sha512" "${base}.pom" "${base}.jar.sha512" "${base}.jar"; do
    mv -f "${stage_dir}/${file}" "${target_dir}/${file}"
  done

  echo "PREFETCHED & VERIFIED (SHA-512 OK): org.robolectric:android-all-instrumented:${version}"
}

for version in "${VERSIONS[@]}"; do
  prefetch_version "$version"
done

echo "All required Robolectric SDK artifacts are verified in ${M2_REPO}/${GROUP_PATH}."
