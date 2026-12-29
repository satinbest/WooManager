# AGENTS.md

Permanent rules to follow in every task on WooManager:

- Keep the existing architecture, Persian RTL + English LTR localization, Jalali (and Gregorian) date support, and `signingConfigs`. Do not add Firebase or a backend server.
- In every task:
  - Increment `versionCode` by 1 in `app/build.gradle.kts`.
  - Bump the patch segment of `versionName` in `app/build.gradle.kts`.
  - Update `CHANGELOG.md` with Persian release notes for the new version.
  - Add automated tests for any new logic.
- Never commit APKs, keystores, or secrets.
- Never claim a build or test passed unless you actually ran it in the current environment and saw it succeed.
