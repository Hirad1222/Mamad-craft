# Networking guide — letting your friends connect

This document explains what the in-app diagnostics mean and what to do about
them. The same content is summarized inside the app; this page goes deeper.

## Ports used by Minecraft

| Service | Protocol | Default port | Expose to internet? |
| --- | --- | --- | --- |
| Java game server | TCP | 25565 | Yes (if you host publicly) |
| Bedrock game server | UDP | 19132 | Yes (if you host publicly) |
| RCON | TCP | 25575 | **Never directly** — use SSH tunnel or localhost only |
| SSH (for remote management) | TCP | 22 | Yes, ideally key-only auth |

## What the diagnostics check

1. **Local interfaces** — the IPv4 address(es) of this device on each network.
2. **Public IP** — fetched from `api.ipify.org` (with a fallback). Only the
   address is requested; nothing else leaves the device.
3. **NAT / CGNAT assessment** — compares the public address against the
   private ranges of the device to classify your situation (see below).
4. **Local port availability** — can this device bind the configured game port.
5. **Reachability** — plain TCP connect to the game and RCON ports of the host
   you enter.

Testing from the same Wi-Fi as the server proves little: a successful local
connect does not mean the internet can reach you. Re-test from mobile data.

## NAT verdicts and what they mean

### CGNAT likely (public IP in 100.64.0.0/10)

Your ISP uses carrier-grade NAT: hundreds of subscribers share one public IPv4
address, and inbound connections cannot be routed to you. **Port forwarding on
your own router cannot work.** Options:

- Ask your ISP for a real (static or dynamic) public IPv4 — often a paid
  business-tier option.
- Use IPv6 if your ISP provides it (Minecraft handles IPv6 fine).
- Use a tunnel service or VPN (below).
- Host the server on a VPS and manage it remotely with this app.

### Double NAT (public IP is itself private, e.g. 10.x/172.16.x/192.168.x)

There is another router/NAT between your router and the internet (common with
some ISPs' optical modems or building networks). Forwarding on your router is
not enough — configure the upstream device, or use a tunnel/VPN as above.

### Port forwarding possible (public IP + private LAN)

Single NAT. Forward on your router: map an external **TCP** port (Java) or
**UDP** port (Bedrock) to your device's LAN IP and the Minecraft port. Then
test from mobile data. Keep RCON un-forwarded.

## Tunneling and alternative architectures

All of these work behind CGNAT because they create **outbound** connections:

- **Tunnel relays (playit.gg and similar)** — a relay with a public address
  forwards players into your network. Read the provider's terms and privacy
  policy; you are trusting them with traffic visibility. Mamad Craft never
  configures a tunnel for you automatically — this is a deliberate product
  decision.
- **Peer-to-peer VPN (Tailscale / WireGuard / ZeroTier)** — your friends join
  a virtual network; the server address becomes the VPN address. No public
  port is exposed at all. Great for small friend groups.
- **VPS + frp/WireGuard relay** — rent a small VPS with a public IP, run a
  relay there, keep the actual game server at home; or just run the server on
  the VPS and manage it with Mamad Craft's remote features (RCON + SSH + SFTP).

## راهنمای فارسی (خلاصه)

- درگاه‌های پیش‌فرض: جاوا **TCP ۲۵۵۶۵**، بدراک **UDP ۱۹۱۳۲**، RCON **TCP ۲۵۵۷۵**.
- اگر IP عمومی شما با **۱۰۰.۶۴ تا ۱۰۰.۱۲۷** شروع شود، یعنی CGNAT دارید و
  فوروارد پورت روی روتر شما کار نمی‌کند. راه‌حل: تونل (مثل playit.gg)، VPN
  (مثل Tailscale/WireGuard)، یا اجرای سرور روی VPS.
- اگر IP عمومی شما خصوصی باشد (مثلاً ۱۰.x یا ۱۹۲.۱۶۸.x)، دو NAT پشت سر هم
  دارید؛ باید تنظیم مودم اصلی ISP را عوض کنید یا از تونل استفاده کنید.
- RCON را هرگز مستقیم به اینترنت باز نکنید؛ از تونل SSH برنامه استفاده کنید.
- تست نهایی را همیشه با دیتای موبایل انجام دهید، نه وای‌فای خودتان.
