#!/usr/bin/env bash
set -euo pipefail

# Verifies WooManager APK metadata, release-tag alignment, changelog notes,
# cryptographic signature validity, and SHA-256 signing certificate fingerprint.
#
# Never prints passwords, keystores, or secret environment variables.

APK_PATH=""
EXPECTED_PACKAGE="com.aistudio.woomanager.xkrvqp"
EXPECTED_VERSION_NAME=""
EXPECTED_VERSION_CODE=""
RELEASE_TAG=""
PREVIOUS_VERSION_CODE=""
CHANGELOG_PATH=""
EXPECTED_CERT_SHA256="${EXPECTED_APK_CERT_SHA256:-}"
REQUIRE_FINGERPRINT="false"
GRADLE_FILE="app/build.gradle.kts"

usage() {
  cat <<'EOF'
Usage: verify_release_apk.sh --apk <path> [options]

Options:
  --apk <path>                    Path to APK file to verify (required)
  --gradle-file <path>            Path to app/build.gradle.kts (default: app/build.gradle.kts)
  --expected-package <id>         Expected applicationId (default: com.aistudio.woomanager.xkrvqp)
  --expected-version-name <ver>   Expected versionName (default: parsed from gradle file)
  --expected-version-code <code>  Expected versionCode (default: parsed from gradle file)
  --release-tag <tag>             Expected release tag (must match v<versionName> or <versionName>)
  --previous-version-code <code>  Optional previous released versionCode (enforces strictly greater)
  --changelog <path>              Optional CHANGELOG.md path to verify matching non-empty section
  --expected-cert-sha256 <hex>    Expected SHA-256 certificate fingerprint (or env EXPECTED_APK_CERT_SHA256)
  --require-fingerprint           Fail closed if expected SHA-256 certificate fingerprint is missing
  -h, --help                      Show this help message
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --apk) APK_PATH="$2"; shift 2 ;;
    --gradle-file) GRADLE_FILE="$2"; shift 2 ;;
    --expected-package) EXPECTED_PACKAGE="$2"; shift 2 ;;
    --expected-version-name) EXPECTED_VERSION_NAME="$2"; shift 2 ;;
    --expected-version-code) EXPECTED_VERSION_CODE="$2"; shift 2 ;;
    --release-tag) RELEASE_TAG="$2"; shift 2 ;;
    --previous-version-code) PREVIOUS_VERSION_CODE="$2"; shift 2 ;;
    --changelog) CHANGELOG_PATH="$2"; shift 2 ;;
    --expected-cert-sha256) EXPECTED_CERT_SHA256="$2"; shift 2 ;;
    --require-fingerprint) REQUIRE_FINGERPRINT="true"; shift ;;
    -h|--help) usage; exit 0 ;;
    *) echo "ERROR: Unknown argument: $1" >&2; exit 2 ;;
  esac
done

if [[ -z "$APK_PATH" ]]; then
  echo "ERROR: --apk is required." >&2
  exit 2
fi

if [[ ! -f "$APK_PATH" ]] || [[ ! -s "$APK_PATH" ]]; then
  echo "ERROR: APK does not exist or is empty: $APK_PATH" >&2
  exit 1
fi

find_build_tool() {
  local tool_name="$1"
  if command -v "$tool_name" >/dev/null 2>&1; then
    command -v "$tool_name"
    return 0
  fi
  local sdk_root="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
  if [[ -n "$sdk_root" ]] && [[ -d "$sdk_root/build-tools" ]]; then
    local candidate
    candidate="$(ls -1d "$sdk_root/build-tools"/* 2>/dev/null | sort -V | tail -n1 || true)"
    if [[ -n "$candidate" ]] && [[ -x "$candidate/$tool_name" ]]; then
      echo "$candidate/$tool_name"
      return 0
    fi
  fi
  return 1
}

# 1. Resolve expected version metadata from Gradle if not explicitly passed
if [[ -f "$GRADLE_FILE" ]]; then
  if [[ -z "$EXPECTED_VERSION_NAME" ]]; then
    EXPECTED_VERSION_NAME="$(python3 -c '
import re, sys
text = open(sys.argv[1], encoding="utf-8").read()
m = re.search(r"versionName\s*=\s*\"([^\"]+)\"", text)
print(m.group(1) if m else "")
' "$GRADLE_FILE")"
  fi
  if [[ -z "$EXPECTED_VERSION_CODE" ]]; then
    EXPECTED_VERSION_CODE="$(python3 -c '
import re, sys
text = open(sys.argv[1], encoding="utf-8").read()
m = re.search(r"versionCode\s*=\s*(\d+)", text)
print(m.group(1) if m else "")
' "$GRADLE_FILE")"
  fi
fi

# 2. Extract APK metadata via aapt2 (preferred)
AAPT2="$(find_build_tool aapt2 || true)"
if [[ -z "$AAPT2" ]]; then
  echo "ERROR: aapt2 not found in PATH or ANDROID_SDK_ROOT/build-tools." >&2
  exit 1
fi

BADGING="$("$AAPT2" dump badging "$APK_PATH")"

APK_METADATA="$(python3 -c '
import re, sys
text = sys.stdin.read()
pkg = re.search(r"package:\s+name=\x27([^\x27]+)\x27\s+versionCode=\x27(\d+)\x27\s+versionName=\x27([^\x27]+)\x27", text)
if not pkg:
    sys.exit(1)
print(f"{pkg.group(1)}|{pkg.group(2)}|{pkg.group(3)}")
' <<< "$BADGING")" || {
  echo "ERROR: Could not parse package metadata from aapt2 output." >&2
  exit 1
}

IFS='|' read -r ACTUAL_PACKAGE ACTUAL_VERSION_CODE ACTUAL_VERSION_NAME <<< "$APK_METADATA"

echo "APK package:     $ACTUAL_PACKAGE"
echo "APK versionCode: $ACTUAL_VERSION_CODE"
echo "APK versionName: $ACTUAL_VERSION_NAME"
APK_SIZE_BYTES="$(wc -c < "$APK_PATH" | tr -d ' ')"
echo "APK size bytes:  $APK_SIZE_BYTES"

if [[ "$ACTUAL_PACKAGE" != "$EXPECTED_PACKAGE" ]]; then
  echo "ERROR: Package ID mismatch (actual='$ACTUAL_PACKAGE', expected='$EXPECTED_PACKAGE')." >&2
  exit 1
fi

if [[ -n "$EXPECTED_VERSION_NAME" ]] && [[ "$ACTUAL_VERSION_NAME" != "$EXPECTED_VERSION_NAME" ]]; then
  echo "ERROR: versionName mismatch (actual='$ACTUAL_VERSION_NAME', expected='$EXPECTED_VERSION_NAME')." >&2
  exit 1
fi

if [[ -n "$EXPECTED_VERSION_CODE" ]] && [[ "$ACTUAL_VERSION_CODE" != "$EXPECTED_VERSION_CODE" ]]; then
  echo "ERROR: versionCode mismatch (actual='$ACTUAL_VERSION_CODE', expected='$EXPECTED_VERSION_CODE')." >&2
  exit 1
fi

# 3. Validate strict semantic version & release tag alignment
python3 - "$ACTUAL_VERSION_NAME" "$RELEASE_TAG" "$ACTUAL_VERSION_CODE" "$PREVIOUS_VERSION_CODE" <<'PY'
import re, sys

ver, tag, vcode_str, prev_vcode_str = sys.argv[1:5]
if not re.fullmatch(r"\d+\.\d+\.\d+", ver.strip()):
    print(f"ERROR: Invalid semantic versionName '{ver}'. Expected MAJOR.MINOR.PATCH.", file=sys.stderr)
    sys.exit(1)

if tag:
    t = tag.strip()
    if t not in (f"v{ver}", ver):
        print(f"ERROR: Release tag '{t}' does not match APK versionName '{ver}'.", file=sys.stderr)
        sys.exit(1)

vcode = int(vcode_str)
if vcode <= 0:
    print(f"ERROR: Invalid versionCode '{vcode}'.", file=sys.stderr)
    sys.exit(1)

if prev_vcode_str:
    prev = int(prev_vcode_str)
    if vcode <= prev:
        print(f"ERROR: Downgrade/duplicate versionCode rejected (new={vcode}, previous={prev}).", file=sys.stderr)
        sys.exit(1)
PY

# 4. Validate CHANGELOG.md section if provided
if [[ -n "$CHANGELOG_PATH" ]]; then
  if [[ ! -f "$CHANGELOG_PATH" ]]; then
    echo "ERROR: Changelog file not found: $CHANGELOG_PATH" >&2
    exit 1
  fi
  python3 - "$CHANGELOG_PATH" "$ACTUAL_VERSION_NAME" <<'PY'
import re, sys
path, version = sys.argv[1], sys.argv[2].strip()
text = open(path, encoding="utf-8").read()
sections = re.split(r"(?m)^(?=##\s+)", text)
pat = re.compile(rf"^##\s+v?{re.escape(version)}(?:\s|$|\()")
matched = next((s.strip() for s in sections if pat.match(s.strip())), None)
if not matched:
    print(f"ERROR: CHANGELOG.md missing section for version {version}.", file=sys.stderr)
    sys.exit(1)
body = "\n".join(matched.splitlines()[1:]).strip()
if not body:
    print(f"ERROR: CHANGELOG.md section for version {version} is empty.", file=sys.stderr)
    sys.exit(1)
print(f"CHANGELOG verified for version {version} ({len(body)} chars).")
PY
fi

# 5. Verify APK cryptographic signature and SHA-256 certificate fingerprint via apksigner
APKSIGNER="$(find_build_tool apksigner || true)"
if [[ -z "$APKSIGNER" ]]; then
  echo "ERROR: apksigner not found in PATH or ANDROID_SDK_ROOT/build-tools." >&2
  exit 1
fi

VERIFY_OUTPUT="$("$APKSIGNER" verify --verbose --print-certs "$APK_PATH")" || {
  echo "ERROR: apksigner verification failed for $APK_PATH" >&2
  exit 1
}

CERT_INFO="$(python3 -c '
import re, sys
text = sys.stdin.read()
sha_match = re.search(r"certificate SHA-256 digest:\s*([0-9a-fA-F:]+)", text)
dn_match = re.search(r"certificate DN:\s*(.+)", text)
if not sha_match:
    sys.exit(1)
digest = sha_match.group(1).replace(":", "").upper()
dn = dn_match.group(1).strip() if dn_match else "UNKNOWN"
print(f"{digest}|{dn}")
' <<< "$VERIFY_OUTPUT")" || {
  echo "ERROR: Could not extract signer SHA-256 digest from apksigner output." >&2
  exit 1
}

IFS='|' read -r ACTUAL_SHA256 SIGNER_DN <<< "$CERT_INFO"
echo "Signer DN:       $SIGNER_DN"
echo "Signer SHA-256:  $ACTUAL_SHA256"

if echo "$SIGNER_DN" | grep -qiE "Android Debug|WooManager Persistent"; then
  echo "SIGNING CLASS:   DEBUG-SIGNED (NOT a production Google Play release certificate)"
else
  echo "SIGNING CLASS:   NON-DEBUG CERTIFICATE"
fi

# 6. Constant-time SHA-256 fingerprint validation (fail closed when required)
python3 - "$ACTUAL_SHA256" "$EXPECTED_CERT_SHA256" "$REQUIRE_FINGERPRINT" <<'PY'
import hmac, re, sys

actual, expected_raw, require_flag = sys.argv[1:4]
require = require_flag == "true"

def normalize(val: str):
    if not val or not val.strip():
        return None
    cleaned = re.sub(r"[:\-\s]", "", val).upper()
    return cleaned if re.fullmatch(r"[0-9A-F]{64}", cleaned) else None

norm_actual = normalize(actual)
if not norm_actual:
    print("ERROR: Extracted APK SHA-256 fingerprint is malformed.", file=sys.stderr)
    sys.exit(1)

if not expected_raw or not expected_raw.strip():
    if require:
        print(
            "ERROR: EXPECTED_APK_CERT_SHA256 is required for publishing but is missing. "
            "Fail-closed to prevent signing identity drift.",
            file=sys.stderr,
        )
        sys.exit(1)
    print("Fingerprint check: SKIPPED (no EXPECTED_APK_CERT_SHA256 provided).")
    sys.exit(0)

norm_expected = normalize(expected_raw)
if not norm_expected:
    print("ERROR: EXPECTED_APK_CERT_SHA256 is malformed (expected 64 hex chars).", file=sys.stderr)
    sys.exit(1)

if not hmac.compare_digest(norm_actual, norm_expected):
    print(
        f"ERROR: Signing certificate SHA-256 mismatch!\n"
        f"  actual:   {norm_actual}\n"
        f"  expected: {norm_expected}",
        file=sys.stderr,
    )
    sys.exit(1)

print("Fingerprint check: PASSED (matches approved signing certificate).")
PY

echo "ALL APK VERIFICATION CHECKS PASSED."
