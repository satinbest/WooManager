# Build Guide & Release Instructions

## Requirements
- Android Studio (latest stable supporting AGP 9.1.1)
- JDK 11+ (matching `compileOptions`)
- Minimum Android Version: API 26 (Android 8.0)

## Local Build & Tests
```bash
./gradlew :app:compileDebugKotlin
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

## Verifying APK Metadata & Signing Identity
Run the automated verification script before distributing any APK:
```bash
EXPECTED_APK_CERT_SHA256="<approved-64-hex-sha256>" \
bash scripts/verify_release_apk.sh \
  --apk app/build/outputs/apk/debug/app-debug.apk \
  --expected-package com.aistudio.woomanager.xkrvqp \
  --release-tag v1.0.35 \
  --changelog CHANGELOG.md \
  --require-fingerprint
```
The script verifies APK existence/non-empty size, `applicationId`, `versionName`, `versionCode`, release-tag match, optional monotonic `versionCode` upgrade, `CHANGELOG.md` release notes, `apksigner` signature validity, and constant-time SHA-256 certificate fingerprint matching.

## Persistent APK Signing in GitHub Actions (Current Debug-Signed Track)
GitHub Actions **never** generates a new random keystore and **never** falls back to `actions/cache` for signing identity. The publish job fails closed unless both values are configured under **Settings → Secrets and variables → Actions**:
1. **Repository secret `DEBUG_KEYSTORE_BASE64`**: base64-encoded persistent `debug.keystore` matching the certificate installed on devices (`base64 -w 0 debug.keystore`).
2. **Repository variable (or secret) `EXPECTED_APK_CERT_SHA256`**: the approved 64-character SHA-256 certificate digest printed by `apksigner verify --print-certs <apk>`.

Publishing only runs on tag pushes (`v*`) or manual `workflow_dispatch`, after `:app:testDebugUnitTest` and `scripts/verify_release_apk.sh --require-fingerprint` pass. Published APKs are explicitly labeled **debug-signed** and must not be represented as Google Play production releases.

## Production Release Signing Migration Plan (Owner-Managed)
`app/build.gradle.kts` already defines a separate `release` `signingConfig` reading `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` (alias `upload`). When ready to migrate to a production release track:
1. Generate a dedicated upload keystore offline on an owner-controlled machine and back it up securely in a password manager / encrypted vault (never commit `.jks` / `.keystore` files or passwords to Git).
2. Store `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_PASSWORD`, and `EXPECTED_RELEASE_CERT_SHA256` in GitHub Secrets/Variables (or Play App Signing).
3. Add a separate release job running `./gradlew :app:bundleRelease` (Play Store) or `:app:assembleRelease` (direct distribution), verifying with `scripts/verify_release_apk.sh --require-fingerprint`.
4. **Upgrade continuity notice:** Android enforces same-certificate upgrades. Devices running a **debug-signed** APK **cannot** in-place upgrade to a APK signed with a different production certificate without an intentional one-time migration (export/record store URLs and API keys manually beforehand, uninstall debug build, install production build, reconnect stores). Do **not** rotate keys silently.
