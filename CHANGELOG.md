# Changelog

All notable changes to Mamad Craft Mobile are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/)
and the project uses [Semantic Versioning](https://semver.org/).

## [1.0.1] - 2026-12-02

### Fixed
- First CI run (Ubuntu runner, JDK 17 + Gradle 8.9) surfaced Kotlin compile
  errors that cannot be caught without an Android SDK build. Fixed across 11
  files: missing `kotlinx.serialization.encodeToString` imports, a wrong
  `BackupEntry` import, a jsch `fingerprint` property typo, a non-generic
  `DropdownSelector` erasing enum types, missing `Row` layout imports, a bogus
  `Modifier.weight` import, `stringResource` calls moved out of coroutine
  bodies, Compose `getValue`/`setValue` delegate imports, a `private set` that
  blocked the file-editor dialog, `Text()` receiving raw resource IDs, and a
  ViewModel factory cast.
- Unit-test round: Forge `mods.toml` parser now keeps the first field
  occurrence so `[[dependencies.*]]` blocks cannot overwrite the real `modId`,
  and detects the Minecraft version constraint from the dependency block whose
  header or `modId` is `minecraft` (its `versionRange`), not from a
  non-existent `minecraftVersion` key; backup file names turn whitespace into
  hyphens (`before update` -> `before-update-<stamp>.zip`);
  `ServerProperties.parse` drops trailing blank lines making
  parse/serialize/parse idempotent; test-side fixes for a missing parent
  directory, a `Long` latency assertion, and two missing imports.

## [1.0.0] - 2026-11-29

### Added
- Persian-first UI (full RTL) with an English toggle and system-follow option;
  dark, light, and system themes built on Material 3 and Jetpack Compose.
- Server configuration manager for Java and Bedrock editions with Vanilla,
  Paper, Spigot, Fabric, and Forge profiles: name, port, RCON port, max
  players, memory, game mode, difficulty, MOTD, PvP, and online-mode.
- Clear separation between locally stored configurations and remotely managed
  hosts (PC/VPS).
- Local file skeleton generation: `server.properties`, `eula.txt`, world and
  plugin/mod folders.
- Local server process runner that uses a JVM when one exists on the device
  (e.g. Termux + OpenJDK) and reports a clear, honest message when it does not.
- Remote management over RCON (commands, stop), SSH (start, tunnel, SFTP file
  browsing), with trust-on-first-use host key pinning and Keystore-encrypted
  credential storage.
- Live status probes: Java Server List Ping and Bedrock RakNet ping.
- Network diagnostics: interfaces, public IP, NAT/CGNAT assessment, local port
  availability, and reachability checks with plain-language explanations and
  tunneling/VPN/port-forwarding guidance.
- Mod/plugin manager that reads jar metadata only (fabric.mod.json,
  mods.toml, neoforge.mods.toml, plugin.yml), performs compatibility
  heuristics, and never executes downloads.
- Backup creation/restore with zip-slip protection; optional backup before
  mod deletion.
- GitHub Actions workflows: debug APK on every push/PR, signed release APK on
  version tags, secrets-based signing.
- JVM unit tests for protocol, parsing, validation, backup, and diagnostics
  logic.

### Known limitations (honest)
- A full Java server cannot run on most Android devices without a third-party
  JVM; Bedrock dedicated servers have no Android build at all.
- RCON traffic is unencrypted by protocol; use the built-in SSH tunnel for
  untrusted networks.
- Bedrock has no RCON, so remote commands are unsupported for Bedrock; files,
  backups, and status still work.
- Very long RCON command outputs can be truncated (protocol fragmenting).
- CGNAT users cannot accept inbound connections without a tunnel, VPN, or VPS.
