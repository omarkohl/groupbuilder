# GroupBuilder

Project to form discussion groups based on comfort between individuals as well
as topic preferences.

> This is a fork of [sitakr/groupbuilder](https://bitbucket.org/sitakr/groupbuilder)
> with improvements, such as a web app that replaces the Tally form.

## Web app

The web app replaces the Tally form. Participants register, choose who they
want (and do not want) in their group, their topics and their language. The
admin makes the groups and publishes them.

- Participant page: `/`
- Admin page: `/admin` (user `admin`, password from `ADMIN_PASSWORD`)
- Presenter page: `/present` (for a projector; no login, shows only the
  published groups)

Workflow:

1. On `/admin` → Settings, set the title, description and topics, and
   optionally places for the groups (tables or rooms). Optionally
   add the names of the participants (Participants → Add names). People pick
   their name from this list, like in Tally. If "People can add their name"
   is on, people can also type a new name.
2. Share the participant link ("Copy participant link"). When a person picks
   a name, nobody else can pick it. The person gets a personal link to change
   the answers later or on another device. To free a name, the person clicks
   "Not …? Free this name" (this deletes the answers), or the admin uses
   "Free name" in the menu of the participant.
3. Turn off "Form open" to freeze the answers.
4. At the event, uncheck "Here" for people who did not come (Participants).
   They are left out of new groups. A person who comes late can be added to
   the current round (menu → "Add to round N").
5. Groups → "Make groups". The server tries many groupings and shows the best
   one with a score (broken "Avoid" wishes, language conflicts, met "Together"
   wishes, preferred topics, pairs that met before). Click "Try again" for a
   different one, then "Accept". Repeat for more rounds. Later rounds avoid
   repeated pairs and used topics.
6. Turn on "Groups visible". Each participant sees their own group. To show
   all groups on a projector, open `/present` ("Present" on the admin page).
   It shows the round of the running timer (else the newest round) and goes to
   the next round when you start its timer. Use the arrow keys to look at other
   rounds, `Home` or "Back to now" to go back (it also goes back by itself after
   2 minutes), and `f` for full screen.
7. Optional: start a timer for a round (Groups → round card → minutes →
   "Start timer"). Phones and the projector show the countdown and when the
   round ends. You can pause, resume, add or remove minutes, and stop it.
   Each round remembers its length.

Data: Settings → "Download backup" saves everything in one JSON file.
"Restore backup" loads it again. "Start a new event" keeps the names and
settings, and deletes answers and groups. In Groups, "Download as CSV" and
"Print" export the groups.

All pages are in English and German. The browser language decides; the
EN/DE switch changes it. German texts are in
`src/main/resources/web/de.js`; a unit test checks that every text has one.

All pages work on mobile and desktop, and update automatically.

Configuration (environment variables):

| Variable         | Default                  | Meaning                                    |
|------------------|--------------------------|--------------------------------------------|
| `ADMIN_PASSWORD` | random, written to log   | Password of the admin page                 |
| `PORT`           | `8080`                   | HTTP port                                  |
| `DATA_FILE`      | `data/groupbuilder.json` | All data. Back up this file to keep a copy |

## Run with Docker

```bash
echo "ADMIN_PASSWORD=$(openssl rand -base64 18)" > .env   # once
docker compose up -d --build
# open http://localhost:8080/ and http://localhost:8080/admin
```

- The data is in the Docker volume `groupbuilder-data`. It stays when you
  stop or rebuild the container. `docker compose down -v` deletes it.
- Backup: `docker compose cp groupbuilder:/data/groupbuilder.json .`
- Logs: `docker compose logs -f`
- Stop: `docker compose down`

The port is bound to `127.0.0.1` only. Other computers cannot connect
directly. Use Tailscale to publish it (see below).

## Publish from your laptop with Tailscale

Prerequisites:

- Tailscale is installed and logged in on the laptop (`tailscale status`).
- In the [Tailscale admin console](https://login.tailscale.com/admin/dns),
  "HTTPS Certificates" is enabled.
- For Funnel only: Funnel is allowed for your device in the tailnet policy.
  If not, the `tailscale funnel` command shows a link to enable it.

Start the app (see "Run with Docker"), then choose one:

**Option A: Only people in your tailnet**

```bash
tailscale serve --bg 8080
```

**Option B: Anybody on the internet (participants do not need Tailscale)**

```bash
tailscale funnel --bg 8080
```

The command shows the URL, for example
`https://my-laptop.tail1234.ts.net/`. Give this URL to the participants. The
admin page is at `https://my-laptop.tail1234.ts.net/admin`.

Enter this URL in the admin page → Settings → "Public address". The copied
links and the QR code then use it, also when you open the admin page at
`localhost`. While the form is open, `/present` shows a QR code that people
can scan to join.

Check and stop:

```bash
tailscale funnel status   # or: tailscale serve status
tailscale funnel reset    # or: tailscale serve reset
```

Notes:

- The URL works only while the laptop is on, online, and the container runs.
  Do not let the laptop sleep during the event, also not with the lid closed.
  Keep it awake while a command runs: `systemd-inhibit --what=sleep:idle:handle-lid-switch sleep infinity`
  (Linux) or `caffeinate -dis` (macOS). Stop the command with Ctrl+C after the event.
- `docker compose ps` shows `healthy` while the app answers.
- With Funnel, the admin page is on the internet. It is protected only by
  `ADMIN_PASSWORD`. Use a long random password. After 10 wrong passwords in
  15 minutes, the app blocks that client for the rest of the 15 minutes. It
  finds the client in the `X-Forwarded-For` header that Tailscale sets.
- With Funnel, anybody with the link can open the participant page. To keep
  strangers out, set a join code (Settings; "Make a code" makes one with 8 letters). Without the code, nobody sees
  names or groups or can join. The QR code on `/present`, the "Present"
  button and the copied participant link contain the code. Show it only in
  the room. Wrong codes are blocked like wrong passwords.
- Tailscale gives HTTPS. The app itself uses plain HTTP on `localhost`.

## Develop

Install dependencies (Ubuntu 24.04):

```bash
sudo apt install -y openjdk-21-jdk maven
```

Run:

```bash
mvn clean package
ADMIN_PASSWORD=changeme java -jar target/groupselection-0.0.1-SNAPSHOT.jar
# open http://localhost:8080/ and http://localhost:8080/admin
```

The old command line tool that reads from Tally is still available:

```bash
java -cp target/groupselection-0.0.1-SNAPSHOT.jar net.xmp.mk.groupselection.GroupSelection <tally-api-token>
```

Common commands are in the `Makefile` (`make` lists them):

```bash
make dev        # the app with new mock data on http://localhost:8080, admin password "dev"
make dev-keep   # the same, but keep the data of the last run (data/dev.json)
make test       # unit tests
make e2e        # end-to-end tests
make format     # format Java, pages and e2e tests
make check      # all checks before a commit, as in CI (.github/workflows/ci.yml)
```

`make dev` makes an open event with 18 names: 12 people answered (one of them
is not here), 3 chose their name but did not answer, and 3 names are free. It
prints a personal link for each person; open them in private windows to be
several people at once. It reads the pages from `src/main/resources/web` on each
request: after a change, reload the browser. Java changes need a restart. Set
`PORT` to use another port.

End-to-end tests (Playwright; they build the jar and start it on port 18090):

```bash
cd e2e
npm install
npx playwright install chromium   # once
npx playwright test               # desktop and mobile
npx playwright show-report        # after a failure
```
