# Mamad Craft Mobile

**ماماد کرافت موبایل** — the open-source mobile companion for the
Mamad Craft Minecraft Server Builder.

[![Android CI](https://github.com/Hirad1222/Mamad-craft/actions/workflows/android-ci.yml/badge.svg)](../../actions)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

> The CI badge above points at the official repository
> [`Hirad1222/Mamad-craft`](https://github.com/Hirad1222/Mamad-craft).

Mamad Craft Mobile lets you create, configure, monitor and manage Minecraft
servers from your phone — Persian-first with full RTL support, English
toggle, and a Minecraft-inspired Material 3 interface.

---

## English

### What it does

- **Professional UI** — dark/light/system themes, Material 3 + Jetpack
  Compose, Persian RTL-first layout, original creeper-face branding.
- **Server creation** — Java or Bedrock edition; Vanilla, Paper, Spigot,
  Fabric, Forge software profiles; name, port, RCON port, max players,
  memory, game mode, difficulty, MOTD, PvP, online mode.
- **Server management** — start/stop/restart, console output, command
  sending, `server.properties` editing, file browsing, backups, real status.
- **Network connectivity** — diagnostics for interfaces, public IP, NAT and
  CGNAT detection, port availability and reachability, with honest
  explanations and tunnel/VPN/VPS options for letting friends connect.
- **Remote management** — manage a server on a PC or VPS through RCON and
  SSH/SFTP, optionally wrapped in an encrypted SSH tunnel. Credentials are
  stored in Android Keystore-backed encrypted storage.
- **Mods and plugins** — metadata-only inspection of `.jar` files (Fabric,
  Forge, NeoForge, Bukkit), compatibility heuristics, manual import, backup
  before delete. **Nothing is downloaded or executed automatically.**
- **Open source** — MIT licensed, GitHub Actions CI, reproducible builds.

### What it honestly cannot do

| Expectation | Reality |
| --- | --- |
| Run any Minecraft server natively on Android | A Java server needs a JVM. If Termux + OpenJDK is installed, Mamad Craft can drive it; otherwise it clearly tells you and stays a configuration/remote manager. Bedrock dedicated servers have no official Android build. |
| Bypass CGNAT with port forwarding | Carrier-grade NAT (public IP in `100.64.0.0/10`, or a private ISP address) makes port forwarding impossible. The app detects this and explains tunnels/VPN/VPS options. |
| Encrypt RCON | RCON is plain text by protocol. Use the built-in SSH tunnel option for untrusted networks. |
| Send commands to Bedrock remotely | Bedrock has no RCON. Files, backups and status still work over SFTP. |
| Auto-download mods or server jars | Deliberately not implemented. You import files manually; the app only reads metadata. |

See [docs/NETWORK-GUIDE.md](docs/NETWORK-GUIDE.md) for the full networking
walkthrough and [docs/REMOTE-ACCESS.md](docs/REMOTE-ACCESS.md) for host-side
setup.

### Build it yourself

Requirements: Android Studio (Koala or newer) or a JDK 17 + Android SDK setup.

```bash
git clone https://github.com/Hirad1222/Mamad-craft.git mamad-craft-mobile
cd mamad-craft-mobile
./gradlew assembleDebug          # APK at app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # JVM unit tests
```

Open the folder in Android Studio to develop with previews and the debugger.

### Get the APK without building

1. Push this project to GitHub (see [docs/GITHUB-SETUP.md](docs/GITHUB-SETUP.md)).
2. Open **Actions → Android CI** on your repository — every push to `main`
   and every pull request builds a debug APK uploaded as the
   **MamadCraft-debug-apk** artifact. Download it from the run page.
3. For signed releases: push a tag like `v1.0.1`. The **Release APK** workflow
   builds a signed APK and attaches it to a GitHub Release. One-time setup:
   add the four signing secrets described in
   [docs/RELEASE-SIGNING.md](docs/RELEASE-SIGNING.md).

### Project layout

```
.github/workflows/      CI (debug APK) and release (signed APK)
app/src/main/           Kotlin sources, resources, strings (en + fa)
app/src/test/           JVM unit tests (protocol, parsing, backups, …)
docs/                   Networking, remote access, signing, GitHub setup
gradle/libs.versions.toml  Version catalog
```

Core technology: Kotlin 2.0, Jetpack Compose, Material 3, DataStore,
kotlinx.serialization, jsch (SSH/SFTP), EncryptedSharedPreferences.

---

## فارسی

### ماماد کرافت موبایل چیست؟

همراه موبایل متن‌بازِ «سازنده سرور ماینکرفت ماماد کرافت». با این برنامه می‌توانید
تنظیمات سرور ماینکرفت را بسازید، ویرایش کنید، وضعیت واقعی سرور را ببینید، کنسول
و دستورات را اجرا کنید، از دنیاها نسخه پشتیبان بگیرید و مادها را مدیریت کنید —
همه با رابط فارسی راست‌به‌چپ و پشتیبانی کامل از انگلیسی.

### صادقانه: محدودیت‌ها

- اجرای کامل سرور جاوا روی خود گوشی به یک زمان‌اجرای جاوا (مثل ترماکس + OpenJDK)
  نیاز دارد؛ بدون آن، برنامه به‌جای ادعای دروغ، راهنمایی می‌کند.
- سرور بدراک اصلاً نسخه اندروید ندارد.
- اگر ISP شما CGNAT دارد (IP عمومی در بازه ۱۰۰.۶۴ تا ۱۰۰.۱۲۷)، فوروارد پورت کار
  نمی‌کند؛ برنامه این را تشخیص می‌دهد و تونل/VPN/VPS را پیشنهاد می‌دهد.
- ترافیک RCON رمزنگاری ندارد؛ برای شبکه نامطمئن از تونل SSH داخلی استفاده کنید.

### دریافت نسخه نصبی

پروژه را به گیت‌هاب بفرستید؛ سپس از تب **Actions** فایل APK ساخته‌شده را دانلود
کنید. برای نسخه امضاشده، یک تگ مانند `v1.0.0` بزنید تا در **Releases** قرار بگیرد.
راهنمای کامل: `docs/GITHUB-SETUP.md`.

### مشارکت

هر مشارکتی خوش‌آمد است — ترجمه، رابط کاربری، پروتکل‌ها، تست. لطفاً
[CONTRIBUTING.md](CONTRIBUTING.md) را بخوانید.

## License

MIT — see [LICENSE](LICENSE).
