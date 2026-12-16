# Deploy

## Configuration

Environment variables:

| Variable         | Default                  | Meaning                                    |
|------------------|--------------------------|--------------------------------------------|
| `ADMIN_PASSWORD` | random, written to log   | Password of the admin page                 |
| `PORT`           | `8080`                   | HTTP port                                  |
| `DATA_FILE`      | `data/groupbuilder.json` | All data. Back up this file to keep a copy |

## Docker

```bash
echo "ADMIN_PASSWORD=$(openssl rand -base64 18)" > .env   # once
docker compose up -d --build
```

- The data is in the Docker volume `groupbuilder-data`. It stays when you stop
  or rebuild the container. `docker compose down -v` deletes it.
- Backup: `docker compose cp groupbuilder:/data/groupbuilder.json .`
- Logs: `docker compose logs -f`. Stop: `docker compose down`.
- `docker compose ps` shows `healthy` while the app answers.

The port is bound to `127.0.0.1` only. Use Tailscale to publish it.

## Publish from your laptop with Tailscale

Prerequisites:

- Tailscale is installed and logged in (`tailscale status`).
- "HTTPS Certificates" is enabled in the
  [Tailscale admin console](https://login.tailscale.com/admin/dns).
- For Funnel only: Funnel is allowed for your device. If not,
  `tailscale funnel` shows a link to enable it.

Choose one:

```bash
tailscale serve --bg 8080    # only people in your tailnet
tailscale funnel --bg 8080   # anybody on the internet
```

The command shows the URL, for example `https://my-laptop.tail1234.ts.net/`.
Enter it in `/admin` → Settings → "Public address". The copied links and the
QR code then use it.

Check and stop:

```bash
tailscale funnel status   # or: tailscale serve status
tailscale funnel reset    # or: tailscale serve reset
```

Notes:

- The URL works only while the laptop is on, online, and the container runs.
  Do not let the laptop sleep, also not with the lid closed:
  `systemd-inhibit --what=sleep:idle:handle-lid-switch sleep infinity` (Linux)
  or `caffeinate -dis` (macOS). Stop it with Ctrl+C after the event.
- With Funnel, the admin page is on the internet, protected only by
  `ADMIN_PASSWORD`. Use a long random password. After 10 wrong passwords in 15
  minutes, the app blocks that client (found in the `X-Forwarded-For` header)
  for the rest of the 15 minutes.
- With Funnel, anybody with the link can open the participant page. Set a join
  code (Settings → "Make a code"). Without it, nobody sees names or groups or
  can join. The QR code on `/present`, the "Present" button and the copied
  participant link contain the code. Wrong codes are blocked like wrong
  passwords.
- Tailscale gives HTTPS. The app itself uses plain HTTP on `localhost`.
