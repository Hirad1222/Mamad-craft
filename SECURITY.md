# Security Policy

## Supported versions

| Version | Supported |
| --- | --- |
| 1.0.x | Yes |

## Reporting a vulnerability

Please use GitHub's **Private vulnerability reporting** (Security tab →
Report a vulnerability) rather than a public issue. Include steps to
reproduce, affected versions, and any relevant logs. You will get a response
within 7 days; fixes ship as patch releases when warranted.

## Security design of this app

- **Credential storage** — RCON/SSH passwords live exclusively in
  `EncryptedSharedPreferences` (AES-256-GCM values, AES-256-SIV keys, master
  key in the Android Keystore). The backing file is excluded from cloud
  backups and device transfer (`res/xml/data_extraction_rules.xml`).
- **SSH host key pinning** — the first fingerprint seen for a host is stored;
  any later change aborts the connection and is surfaced as a possible
  man-in-the-middle attack (`SshSecurityException`).
- **Zip-slip protection** — backup restore rejects archive entries whose
  canonical path escapes the target directory.
- **Path containment** — local file browsing rejects any path outside the
  server root, including `..` traversal segments.
- **No automatic execution** — mods/plugins are only unzipped for metadata
  reading (in memory); nothing is ever downloaded or launched automatically.
- **No secrets in generated files** — generated `server.properties` files
  contain a placeholder RCON password, never a real one.
- **RCON honesty** — RCON is plain text by protocol. The app warns about this
  and offers an SSH tunnel; it never silently exposes RCON beyond what the
  user configures.

## User hardening checklist

- Keep `online-mode=true` unless you have a strong reason.
- Enable a whitelist for public servers.
- Never expose RCON (TCP 25575 by default) directly to the internet — tunnel
  it or bind it to localhost.
- Use long, unique RCON/SSH passwords; prefer SSH keys where possible.
- Keep regular backups (the app makes it a two-tap operation).
