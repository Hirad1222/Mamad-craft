# Publishing Mamad Craft Mobile to GitHub and getting the APK

This guide takes you from this source archive to an installable APK with zero
local build tooling.

## 1. Create the repository

1. Sign in at github.com and create a **new empty repository** named e.g.
   `mamad-craft-mobile` (public or private — Actions works on both).
2. Do **not** initialize it with a README (we already have one).

## 2. Push the source

```bash
cd mamad-craft-mobile
git init
git checkout -b main
git add .
git commit -m "feat: initial Mamad Craft Mobile release"
git remote add origin https://github.com/<your-username>/mamad-craft-mobile.git
git push -u origin main
```

Replace `<your-username>` everywhere (also the badge in `README.md`).

> Prefer the web UI? On the repo page choose **uploading an existing file**,
> drag the contents of this folder (without `build/` leftovers), and commit.
> The command line is more reliable for nested folders like `.github/`.

## 3. First build (debug APK)

1. Open your repository → **Actions** tab.
2. The **Android CI** workflow starts automatically on the push to `main`.
3. Wait for the green check (~5–10 minutes on first run). The workflow runs
   unit tests, builds the debug APK, and uploads it as an artifact named
   **MamadCraft-debug-apk**.
4. Click the workflow run → **Artifacts** → download
   `MamadCraft-debug-apk.zip` → unzip → you get `app-debug.apk`.
5. Transfer it to your phone and install (allow "install unknown apps" for
   your browser/file manager). This is a debug build: fine for personal use.

Every future push to `main` and every pull request rebuilds the APK — you
always have a fresh artifact.

## 4. Signed release (recommended before sharing widely)

1. Follow `docs/RELEASE-SIGNING.md` to create a keystore and add the four
   secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`,
   `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`).
2. Then:

   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```

3. The **Release APK** workflow builds a signed APK and attaches it to a
   GitHub Release under your repository's **Releases** page. Anyone can
   download `MamadCraft-v1.0.0.apk` from there — no GitHub account needed.

## 5. Troubleshooting

| Symptom | Fix |
| --- | --- |
| CI fails at "Refresh Gradle wrapper" | Ensure `.github/workflows/` and `gradle/` were actually pushed (hidden folders get skipped by some drag-and-drop uploads). |
| Release workflow says missing secret | The four signing secrets are not set yet — see step 4 or docs/RELEASE-SIGNING.md. |
| APK installs but shows "app not installed" | Debug APKs use the `.debug` application id; uninstall any older build with the same id first. |
| You want a different package name | Change `applicationId`/`namespace` in `app/build.gradle.kts` and the `package`/`namespace` attributes consistently. |

## 6. Optional: clone-and-develop

```bash
git clone https://github.com/<your-username>/mamad-craft-mobile.git
```

Open the folder in Android Studio — everything (version catalog, wrapper, CI)
is configured so the first sync just works.
