# Security Policy & Architecture

- **Mandatory HTTPS**: `network_security_config.xml` sets `cleartextTrafficPermitted="false"` and trusts only system certificate authorities.
- **No Credentials in URL or Logcat**: HTTP Basic Auth is passed strictly via the `Authorization` header. `HttpLoggingInterceptor` is disabled.
- **Redirect Protection**: OkHttp redirects are handled manually; `Authorization` headers are stripped before following any cross-origin redirect.
- **Android Keystore Encryption**: Consumer Key, Consumer Secret, WordPress username, and WordPress Application Password are encrypted with AES-256-GCM backed by `AndroidKeyStore`.
- **Backup Exclusion**: `android:allowBackup="false"`, plus explicit exclusions in `backup_rules.xml` and `data_extraction_rules.xml`.
- **No Analytics / Ads / Telemetry**: Zero Firebase, ad SDKs, or third-party tracking libraries are included.
- **Minimal Permissions**: Uses Android Photo Picker (`PickVisualMedia`), `Intent.ACTION_DIAL`, `Intent.ACTION_SENDTO` (`smsto:`/`mailto:`), and `FileProvider` — no broad storage or SMS/call-log permissions.
- **Biometric App Lock**: Supports fingerprint / device credentials via `BiometricPrompt`.
- **Offline Guardrails**: Sensitive mutations (refunds, deletes, status updates, product/stock edits) are strictly blocked while offline.
