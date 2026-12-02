# Release signing (GitHub secrets only)

Release APKs are signed in GitHub Actions using four repository secrets.
**Never commit a keystore or any password to this repository** — `.gitignore`
already excludes `*.jks`, `*.keystore`, and `keystore.properties`.

## 1. Create a keystore (one time, on your machine)

```bash
keytool -genkeypair -v \
  -keystore mamad-craft-release.keystore \
  -alias mamadcraft \
  -keyalg RSA -keysize 4096 -validity 10000
```

Store it somewhere safe and back it up (losing it means losing the ability to
publish updates to the same app identity).

## 2. Base64-encode the keystore

```bash
base64 -w0 mamad-craft-release.keystore > keystore.b64   # Linux
base64 -i mamad-craft-release.keystore -o keystore.b64   # macOS
```

## 3. Add the secrets

GitHub → your repository → **Settings → Secrets and variables → Actions →
New repository secret**:

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | contents of `keystore.b64` |
| `ANDROID_KEYSTORE_PASSWORD` | keystore password |
| `ANDROID_KEY_ALIAS` | e.g. `mamadcraft` |
| `ANDROID_KEY_PASSWORD` | key password |

## 4. Cut a release

```bash
git tag v1.0.1
git push origin v1.0.1
```

The **Release APK** workflow will:

1. decode the keystore into `$RUNNER_TEMP` (never written into the repo),
2. pass it to Gradle through the `MC_RELEASE_*` environment variables,
3. build a signed `assembleRelease`,
4. attach `MamadCraft-v1.0.1.apk` to an auto-generated GitHub Release.

## Local signed builds (optional)

The Gradle config signs release builds only when `MC_RELEASE_KEYSTORE` is
present, so local builds stay unsigned unless you explicitly opt in:

```bash
export MC_RELEASE_KEYSTORE=/path/to/mamad-craft-release.keystore
export MC_RELEASE_STORE_PASSWORD=…
export MC_RELEASE_KEY_ALIAS=mamadcraft
export MC_RELEASE_KEY_PASSWORD=…
./gradlew assembleRelease
```

## How the wiring works in code

- `.github/workflows/release.yml` — decodes the secret and exports the env
  vars.
- `app/build.gradle.kts` — creates the `release` signing config only when
  `MC_RELEASE_KEYSTORE` is set; otherwise release builds are unsigned debug-
 gable artifacts and CI fails fast if secrets are missing.
