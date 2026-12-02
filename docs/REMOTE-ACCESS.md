# Remote access — managing a server on a PC or VPS

Mamad Craft Mobile manages servers running elsewhere over three channels:

| Channel | Purpose | Security |
| --- | --- | --- |
| RCON (TCP 25575) | Console commands, `stop` | Plain text — wrap in SSH tunnel |
| SSH (TCP 22) | Starting the server, encrypted tunnel | Encrypted; TOFU key pinning |
| SFTP | Browsing/editing files, deleting | Encrypted (inside SSH) |

## 1. Prepare the host (Java Edition)

In `server.properties` on the host:

```properties
enable-rcon=true
rcon.port=25575
rcon.password=<long-random-password>
```

Restart the server. Keep the password long and random — anyone with it has
full console access.

## 2. Prepare the host (SSH)

Any Linux host with OpenSSH works. Make sure your user can read/write the
server directory. On a VPS, prefer key authentication and keep password auth
only if you must — the app uses password auth over SSH.

## 3. Configure the app

1. Create or edit a server, choose **On a PC / VPS** (remote runtime).
2. Fill in host address, SSH port, SSH user.
3. Save the RCON password and SSH password — they are stored in Android
   Keystore-encrypted storage on your phone only.
4. Optional but recommended: enable **Use SSH tunnel for RCON** so console
   traffic is encrypted end-to-end.

## 4. Daily flow

- **Status** — the app pings the game port (Server List Ping), no credentials
  needed.
- **Console** — tap Connect. With the tunnel enabled the app first opens an
  SSH forward (127.0.0.1:random → host:25575) and connects RCON through it.
- **Start** — runs `nohup java -Xmx… -jar server.jar nogui` inside the
  configured remote directory over SSH. Set the work directory and jar name in
  the editor first. EULA must already be accepted on the host.
- **Stop** — sends `stop` via RCON.
- **Files** — full SFTP browser with the remote work directory as root.

## First-connection fingerprint prompt

The first SSH connection stores the server's host key fingerprint. If a later
connection sees a **different** fingerprint, the app refuses to continue and
shows an error. That is intentional: it protects you against man-in-the-middle
attacks. Only continue if you truly reinstalled/rekeyed the server — then
clear the stored fingerprint for that host.

## Bedrock note

Bedrock dedicated servers have no RCON, so the console and stop command are
unavailable for Bedrock. Start/stop must be done on the host (or via your own
scripts over SSH); Mamad Craft still provides file browsing, backups and
status for Bedrock servers.

## Keeping it running (systemd example)

For 24/7 operation, run the server as a systemd service on the host instead of
relying on `nohup`:

```ini
# /etc/systemd/system/mamadcraft.service
[Unit]
Description=Mamad Craft Minecraft server
After=network.target

[Service]
WorkingDirectory=/opt/mamadcraft
ExecStart=/usr/bin/java -Xmx4096M -jar server.jar nogui
Restart=on-failure
User=minecraft

[Install]
WantedBy=multi-user.target
```

`sudo systemctl enable --now mamadcraft` — then the app's RCON console still
works, and stopping via the app will restart cleanly thanks to
`Restart=on-failure` configuration choices you make.
