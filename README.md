# GroupBuilder

Project to form discussion groups based on comfort between individuals as well
as topic preferences.

## Web app

The web app replaces the Tally form. Participants register, choose who they
want (and do not want) in their group, their topics and their language. The
admin makes the groups and publishes them.

- Participant page: `/`
- Admin page: `/admin` (user `admin`, password from `ADMIN_PASSWORD`)

Workflow:

1. On `/admin`, set the title, description and topics. Optionally add the
   names of the participants (they choose their name from a list, like in
   Tally). If "People can add their own name" is on, people can also type a
   new name.
2. Share the participant link. Each person gets a personal link to change the
   answers later or on another device.
3. Clear "Form is open" to freeze the answers.
4. Click "Generate round 1". The number of not respected "avoid" wishes is
   shown. Generate again until you are satisfied, then "Accept proposal".
   Repeat for more rounds. Later rounds avoid repeated pairs and used topics.
5. Set "Show groups to participants". The participant page shows the groups
   and highlights the group of the person.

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
directly.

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

Tests:

```bash
mvn test
```
