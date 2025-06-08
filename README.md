# GroupBuilder

Project to form discussion groups based on comfort between individuals as well
as topic preferences.

## Develop

Install dependencies (Ubuntu 22.04):

```bash
sudo apt install -y openjdk-21-jdk maven
```

Run:

```bash
mvn clean package
java -jar target/groupselection-0.0.1-SNAPSHOT.jar examples/people.tsv examples/responses.tsv

# or:
mvn exec:java -Dexec.args="examples/people.tsv examples/responses.tsv"
```

Tests:

```bash
mvn test
```
