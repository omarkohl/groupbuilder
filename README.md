# GroupBuilder

Make discussion groups for an event. Participants say who they want (and do not
want) in their group, which texts they read and which language they speak. The
app finds good groups for one or more rounds.

> This is a fork of [sitakr/groupbuilder](https://bitbucket.org/sitakr/groupbuilder)
> with improvements, such as a web app that replaces the Tally form.

![The groups on the projector](docs/images/present.webp)

<p>
  <img src="docs/images/participant-form.webp" alt="The form on a phone" width="280">
  <img src="docs/images/participant-group.webp" alt="The own group and the timer on a phone" width="280">
</p>

## Features

- Form for participants on phone or desktop, with a personal link.
- Groups for many rounds, with a score. Later rounds avoid repeated pairs and
  topics.
- Projector page with QR code, groups and round timer.
- English and German.
- One JSON file for all data. No database.

## Quick start

```bash
echo "ADMIN_PASSWORD=$(openssl rand -base64 18)" > .env
docker compose up -d --build
```

Open <http://localhost:8080/admin> (user `admin`) and
<http://localhost:8080/>.

## Docs

- [Usage](docs/usage.md): run an event, step by step.
- [Deploy](docs/deploy.md): Docker, configuration, publish with Tailscale.
- [Development](docs/development.md): build, test, screenshots.
