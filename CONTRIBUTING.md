# Contributing to Mamad Craft Mobile

Thanks for helping improve the mobile home of the Mamad Craft server builder!

## Development environment

1. Install Android Studio (Koala/Ladybug or newer) — it bundles JDK 17 and the
   Android SDK.
2. Clone the repository and open the root folder. Gradle sync will pull
   dependencies declared in `gradle/libs.versions.toml`.
3. Run the tests before every push:

   ```bash
   ./gradlew testDebugUnitTest
   ```

## Ground rules

- **Honesty first.** Never fake status, invent test results, or pretend a
  feature works when it needs a PC/VPS/JVM. If a limitation exists, surface it
  in the UI and document it (README table, CHANGELOG).
- **Security defaults.** No secrets in code, no automatic download/execution
  of binaries, canonical-path containment for every file operation, and no new
  plaintext credential storage — extend `CredentialStore` instead.
- **Bilingual strings.** Every user-visible string must exist in BOTH
  `res/values/strings.xml` (English) and `res/values-fa/strings.xml`
  (Persian), with identical keys. PRs that break parity are rejected by
  review; run the parity check locally if you touch strings:

  ```bash
  python3 tools/check_strings.py   # optional helper if you add one
  ```

- **RTL-safe layouts.** Use start/end (not left/right) semantics; test with
  the Persian locale enabled.
- **Testable core.** New protocol/parsing/backup logic goes in
  `com.mamadcraft.mobile.core.*` as pure JVM code with unit tests. UI code
  stays thin and delegates to ViewModels.

## Code style

- Kotlin official style; 4-space indentation; `.editorconfig` is enforced by
  the IDE.
- Prefer explicit dependency wiring in `AppContainer` over service locators.
- Compose: state hoisting into ViewModels; composables without side effects.

## Commit and PR conventions

- Conventional commits: `feat:`, `fix:`, `docs:`, `test:`, `refactor:`,
  `ci:`.
- One logical change per PR; include a short description and screenshots for
  UI changes (both Persian and English locales).
- CI must pass (tests + debug APK build) before review.

## Reporting issues

Use GitHub Issues. For security-sensitive reports see
[SECURITY.md](SECURITY.md) — please do not open public issues for
vulnerabilities.

## Translation

Persian strings are the product's first language. When adding or changing a
string, provide the Persian translation in the same PR (you can mark it
`<!-- review translation -->` if unsure). Keep placeholders (`%1$s`, `%1$d`)
identical between the two languages.
