# Development

Install (Ubuntu 24.04):

```bash
sudo apt install -y openjdk-21-jdk maven webp   # webp: only for make screenshots
make setup   # Node.js tools and the Playwright browser
```

Common commands (`make` lists all):

```bash
make dev          # the app with new mock data on http://localhost:8080, admin password "dev"
make dev-keep     # the same, but keep the data of the last run (data/dev.json)
make test         # unit tests
make e2e          # end-to-end tests (Playwright, desktop and mobile)
make screenshots  # make the screenshots in docs/images (WebP)
make format       # format Java, pages and e2e tests
make check        # all checks before a commit, as in CI
```

`make dev` makes an open event with 18 names: 12 people answered (one is not
here), 3 chose their name but did not answer, and 3 names are free. It prints a
personal link for each person; open them in private windows to be several
people at once. Page changes show after a reload. Java changes need a restart.
Set `PORT` to use another port.

The e2e tests build the jar and start it on port 18090. After a failure:
`cd e2e && npx playwright show-report`.

German texts are in `src/main/resources/web/de.js`. A unit test checks that
every text has one.

## Run the jar

```bash
mvn clean package
ADMIN_PASSWORD=changeme java -jar target/groupselection-0.0.1-SNAPSHOT.jar
```

## Old command line tool

The tool that reads from Tally is still available:

```bash
java -cp target/groupselection-0.0.1-SNAPSHOT.jar net.xmp.mk.groupselection.GroupSelection <tally-api-token>
```
