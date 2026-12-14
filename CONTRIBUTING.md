# Contributing to Apex

Thank you for helping improve **Apex**, an open-source personal productivity workspace and accountability system!

## How to Contribute

1. **Fork the repository** and create a feature branch (`git checkout -b feat/my-improvement`).
2. **Keep changes focused and modular** — follow the existing Kotlin + Jetpack Compose + Material 3 patterns under `app/src/main/java/com/example/`.
3. **Never hardcode secrets or API keys** in source code or Gradle files.
4. **Write or update unit tests** in `app/src/test/java/com/example/` for any scoring, date, storage, or task logic changes.
5. **Verify before opening a Pull Request**:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ./gradlew :app:assembleDebug
   ```
6. **Open a Pull Request** describing what changed and why.

## Reporting Bugs

Please open a GitHub Issue with:
- Steps to reproduce
- Expected vs. actual behavior
- Android version / screen size (if UI-related)
