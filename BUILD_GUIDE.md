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
