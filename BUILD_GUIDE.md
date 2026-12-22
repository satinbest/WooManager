# Build Guide & Release Instructions

## Requirements
- Android Studio (latest stable supporting AGP 9.1.1)
- JDK 11+ (matching `compileOptions`)
- Minimum Android Version: API 26 (Android 8.0)

## Local Build & Tests
```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

## Release APK / AAB
1. Generate an upload keystore (`keytool -genkey -v -keystore my-upload-key.jks ...`).
2. Provide `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` via environment variables (never commit secrets to Git).
3. Run:
```bash
./gradlew :app:bundleRelease
```
Output AAB will be located in `app/build/outputs/bundle/release/`.

## Persistent APK Updates in GitHub Actions
To ensure newly built APKs always install smoothly over existing installations on your phone (without signature mismatch errors):
1. Encode your signing keystore once:
   ```bash
   base64 -w 0 debug.keystore
   ```
2. In your GitHub repository go to **Settings → Secrets and variables → Actions → New repository secret**.
3. Create a secret named `DEBUG_KEYSTORE_BASE64` and paste the Base64 output.
4. Even without the secret, `.github/workflows/android-build.yml` caches `debug.keystore` using `actions/cache@v4` (`woomanager-debug-keystore-v1`). Adding the secret makes it permanent even after cache expiration.
5. Note: If your currently installed APK was signed with an earlier random CI key, uninstall that old copy **once** before installing the persistently-signed `v1.0.2` APK; all future updates will install right over it.
