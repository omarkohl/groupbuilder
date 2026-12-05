package net.xmp.mk.groupselection.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.javalin.Javalin;

public class TestWebApp {

	private static final String PASSWORD = "secret";
	private static final String ADMIN = "Basic "
			+ Base64.getEncoder().encodeToString(("admin:" + PASSWORD).getBytes(StandardCharsets.UTF_8));
	private static final ObjectMapper MAPPER = new ObjectMapper();
	private final HttpClient http = HttpClient.newHttpClient();
	private Path dataFile;
	private Instant now = Instant.parse("2026-06-01T18:00:00Z");
	private final Clock clock = new Clock() {
		@Override
		public Instant instant() {
			return now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(final ZoneId zone) {
			return this;
		}
	};
	private Javalin app;

	private record Res(int code, String body) {
		JsonNode json() throws IOException {
			return MAPPER.readTree(body);
		}
	}

	@Before
	public void setUp() throws IOException {
		dataFile = Files.createTempDirectory("groupbuilder").resolve("data.json");
		app = WebApp.create(new Store(dataFile), PASSWORD, clock).start(0);
	}

	@After
	public void tearDown() {
		app.stop();
	}

	private Res call(final String method, final String path, final String authHeader, final String authValue,
			final Object body) throws Exception {
		final HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + path))
				.method(method,
						body == null
								? BodyPublishers.noBody()
								: BodyPublishers.ofString(MAPPER.writeValueAsString(body)))
				.header("Content-Type", "application/json");
		if (authValue != null) {
			request.header(authHeader, authValue);
		}
		final var response = http.send(request.build(), BodyHandlers.ofString());
		return new Res(response.statusCode(), response.body());
	}

	private Res admin(final String method, final String path, final Object body) throws Exception {
		return call(method, path, "Authorization", ADMIN, body);
	}

	private Res user(final String method, final String path, final String token, final Object body) throws Exception {
		return call(method, path, "X-Token", token, body);
	}

	private String register(final String name) throws Exception {
		final Res response = user("POST", "/api/register", null, Map.of("name", name));
		assertThat(response.code()).isEqualTo(200);
		return response.json().get("token").asText();
	}

	private void settings(final Map<String, Object> overrides) throws Exception {
		final Map<String, Object> settings = new java.util.HashMap<>(Map.of("maxGroupSize", 6, "maxEnemies", 3,
				"selfRegistration", true, "phase", "OPEN", "resultsPublished", false));
		settings.putAll(overrides);
		assertThat(admin("PUT", "/api/admin/settings", settings).code()).isEqualTo(200);
	}

	private static String idOf(final JsonNode state, final String name) {
		return StreamSupport.stream(state.get("participants").spliterator(), false)
				.filter(p -> p.get("name").asText().equals(name)).findFirst().get().get("id").asText();
	}

	@Test
	public void adminNeedsPassword() throws Exception {
		assertThat(call("GET", "/admin", null, null, null).code()).isEqualTo(401);
		assertThat(call("GET", "/api/admin/state", null, null, null).code()).isEqualTo(401);
		assertThat(call("GET", "/api/admin/state", "Authorization", "Basic YWRtaW46d3Jvbmc=", null).code())
				.isEqualTo(401);
		assertThat(admin("GET", "/api/admin/state", null).code()).isEqualTo(200);
		assertThat(admin("GET", "/admin", null).code()).isEqualTo(200);
		assertThat(call("GET", "/", null, null, null).code()).isEqualTo(200);
		assertThat(call("GET", "/present", null, null, null).code()).isEqualTo(200);
	}

	@Test
	public void wrongPasswordsBlockTheClient() throws Exception {
		final String wrong = "Basic "
				+ Base64.getEncoder().encodeToString("admin:guess".getBytes(StandardCharsets.UTF_8));
		for (int i = 0; i < LoginLimiter.MAX_FAILURES; i++) {
			assertThat(call("GET", "/api/admin/state", "Authorization", wrong, null).code()).isEqualTo(401);
		}
		assertThat(admin("GET", "/api/admin/state", null).code()).as("even the right password").isEqualTo(429);
		assertThat(call("GET", "/api/event", null, null, null).code()).as("participants are not blocked")
				.isEqualTo(200);

		// Behind a proxy, the address from the proxy counts.
		final HttpRequest request = HttpRequest
				.newBuilder(URI.create("http://localhost:" + app.port() + "/api/admin/state"))
				.header("Authorization", ADMIN).header("X-Forwarded-For", "203.0.113.7").build();
		assertThat(http.send(request, BodyHandlers.ofString()).statusCode()).isEqualTo(200);
	}

	@Test
	public void participantRegistersAndSavesPreferences() throws Exception {
		settings(Map.of("topics", List.of("AI", "Climate"), "maxEnemies", 1));
		admin("POST", "/api/admin/participants", Map.of("names", List.of("Ann", "Bob", "Cid")));
		final JsonNode state = admin("GET", "/api/admin/state", null).json();

		final String token = user("POST", "/api/register", null, Map.of("participantId", idOf(state, "Ann"))).json()
				.get("token").asText();
		assertThat(user("POST", "/api/register", null, Map.of("participantId", idOf(state, "Ann"))).code())
				.isEqualTo(409);

		final Res saved = user("PUT", "/api/me", token, Map.of("friends", List.of(idOf(state, "Bob")), "enemies",
				List.of(idOf(state, "Cid")), "topics", List.of("AI"), "language", "GERMAN"));
		assertThat(saved.code()).isEqualTo(200);
		final JsonNode me = user("GET", "/api/me", token, null).json();
		assertThat(me.get("name").asText()).isEqualTo("Ann");
		assertThat(me.get("submitted").asBoolean()).isTrue();
		assertThat(me.get("language").asText()).isEqualTo("GERMAN");

		// Too many people to avoid
		assertThat(user("PUT", "/api/me", token, Map.of("enemies", List.of(idOf(state, "Bob"), idOf(state, "Cid"))))
				.code()).isEqualTo(400);
		// Unknown topic
		assertThat(user("PUT", "/api/me", token, Map.of("topics", List.of("Cooking"))).code()).isEqualTo(400);
		// Wrong token
		assertThat(user("GET", "/api/me", "nope", null).code()).isEqualTo(401);
		// The public view does not leak tokens or preferences
		assertThat(user("GET", "/api/event", null, null).body()).doesNotContain(token).doesNotContain("GERMAN");
	}

	@Test
	public void closedFormRejectsChanges() throws Exception {
		final String token = register("Ann");
		settings(Map.of("phase", "CLOSED"));
		assertThat(user("PUT", "/api/me", token, Map.of()).code()).isEqualTo(409);
		assertThat(user("POST", "/api/register", null, Map.of("name", "Bob")).code()).isEqualTo(409);
	}

	@Test
	public void selfRegistrationCanBeDisabled() throws Exception {
		settings(Map.of("selfRegistration", false));
		assertThat(user("POST", "/api/register", null, Map.of("name", "Bob")).code()).isEqualTo(400);
	}

	@Test
	public void roundsAreGeneratedAcceptedAndPublished() throws Exception {
		for (final String name : List.of("Ann", "Bob", "Cid", "Dan", "Eve", "Fay")) {
			register(name);
		}
		settings(Map.of("maxGroupSize", 3, "phase", "CLOSED"));

		JsonNode state = admin("POST", "/api/admin/proposal", null).json();
		assertThat(state.get("proposal").get("groups")).hasSize(2);
		state = admin("POST", "/api/admin/proposal/accept", null).json();
		assertThat(state.get("rounds")).hasSize(1);
		assertThat(state.get("proposal").isNull()).isTrue();
		admin("POST", "/api/admin/proposal", null);
		admin("POST", "/api/admin/proposal/accept", null);

		assertThat(user("GET", "/api/event", null, null).json().get("results").isNull()).isTrue();
		settings(Map.of("maxGroupSize", 3, "phase", "CLOSED", "resultsPublished", true, "locations",
				List.of(" Kitchen ", "")));
		final JsonNode results = user("GET", "/api/event", null, null).json().get("results");
		assertThat(results).hasSize(2);
		assertThat(results.get(0).get(0).get("location").asText()).isEqualTo("Kitchen");
		assertThat(results.get(0).get(1).get("location").isNull()).as("more groups than places").isTrue();
		final List<String> roundOneNames = StreamSupport.stream(results.get(0).spliterator(), false)
				.flatMap(g -> StreamSupport.stream(g.get("members").spliterator(), false))
				.map(m -> m.get("name").asText()).sorted().collect(Collectors.toList());
		assertThat(roundOneNames).containsExactly("Ann", "Bob", "Cid", "Dan", "Eve", "Fay");

		state = admin("DELETE", "/api/admin/rounds/last", null).json();
		assertThat(state.get("rounds")).hasSize(1);
	}

	@Test
	public void deletingParticipantRemovesReferences() throws Exception {
		final String token = register("Ann");
		register("Bob");
		final String bob = idOf(admin("GET", "/api/admin/state", null).json(), "Bob");
		user("PUT", "/api/me", token, Map.of("friends", List.of(bob)));
		final JsonNode state = admin("DELETE", "/api/admin/participants/" + bob, null).json();
		assertThat(state.get("participants")).hasSize(1);
		assertThat(state.get("participants").get(0).get("friends")).isEmpty();
	}

	@Test
	public void logoutFreesNameAndDeletesAnswers() throws Exception {
		final String token = register("Ann");
		assertThat(user("POST", "/api/register", null, Map.of("name", "ann")).code()).isEqualTo(409);
		user("PUT", "/api/me", token, Map.of("topics", List.of(), "language", "GERMAN"));

		assertThat(user("POST", "/api/me/release", token, null).code()).isEqualTo(200);

		assertThat(user("GET", "/api/me", token, null).code()).isEqualTo(401);
		final JsonNode ann = admin("GET", "/api/admin/state", null).json().get("participants").get(0);
		assertThat(ann.get("token").isNull()).isTrue();
		assertThat(ann.get("submitted").asBoolean()).isFalse();
		assertThat(ann.get("language").asText()).isEqualTo("BOTH");
		register("Ann");
	}

	@Test
	public void adminFreesNameWithOrWithoutAnswers() throws Exception {
		final String token = register("Ann");
		user("PUT", "/api/me", token, Map.of("language", "GERMAN"));
		final String id = idOf(admin("GET", "/api/admin/state", null).json(), "Ann");

		JsonNode ann = admin("POST", "/api/admin/participants/" + id + "/release", null).json().get("participants")
				.get(0);
		assertThat(ann.get("token").isNull()).isTrue();
		assertThat(ann.get("language").asText()).isEqualTo("GERMAN");
		assertThat(user("GET", "/api/me", token, null).code()).isEqualTo(401);

		register("Ann");
		ann = admin("POST", "/api/admin/participants/" + id + "/release?clearAnswers=true", null).json()
				.get("participants").get(0);
		assertThat(ann.get("language").asText()).isEqualTo("BOTH");
	}

	@Test
	public void absentPeopleAreNotGroupedAndCanJoinLate() throws Exception {
		for (final String name : List.of("Ann", "Bob", "Cid", "Dan")) {
			register(name);
		}
		settings(Map.of("maxGroupSize", 2, "phase", "CLOSED"));
		final String dan = idOf(admin("GET", "/api/admin/state", null).json(), "Dan");

		JsonNode state = admin("PUT", "/api/admin/presence", Map.of("ids", List.of(dan), "here", false)).json();
		assertThat(state.get("participants").get(3).get("absent").asBoolean()).isTrue();
		admin("POST", "/api/admin/proposal", null);
		state = admin("POST", "/api/admin/proposal/accept", null).json();
		assertThat(state.get("rounds").get(0).toString()).doesNotContain(dan);

		state = admin("POST", "/api/admin/participants/" + dan + "/late", null).json();
		assertThat(state.get("rounds").get(0).toString()).contains(dan);
		assertThat(state.get("participants").get(3).get("absent").asBoolean()).isFalse();
		assertThat(admin("POST", "/api/admin/participants/" + dan + "/late", null).code()).isEqualTo(409);
	}

	@Test
	public void unansweredPeopleAreChosenAtTheMomentOfTheClick() throws Exception {
		final String ann = register("Ann");
		register("Bob");
		// The admin page has loaded the list. Then Ann answers, and after that the admin clicks.
		assertThat(user("PUT", "/api/me", ann, Map.of("language", "GERMAN")).code()).isEqualTo(200);

		JsonNode state = admin("PUT", "/api/admin/presence/unanswered", null).json();
		assertThat(state.get("participants").get(0).get("absent").asBoolean()).as("Ann answered").isFalse();
		assertThat(state.get("participants").get(1).get("absent").asBoolean()).isTrue();

		state = admin("PUT", "/api/admin/presence/all", null).json();
		assertThat(state.get("participants").get(1).get("absent").asBoolean()).isFalse();
	}

	@Test
	public void patchChangesOnlyTheGivenSettings() throws Exception {
		settings(Map.of("title", "Book Club", "maxGroupSize", 4, "joinCode", "owl"));

		// For example, another admin page closes the form. It must not undo the other settings.
		JsonNode state = admin("PATCH", "/api/admin/settings", Map.of("phase", "CLOSED")).json();
		assertThat(state.get("phase").asText()).isEqualTo("CLOSED");
		assertThat(state.get("title").asText()).isEqualTo("Book Club");
		assertThat(state.get("maxGroupSize").asInt()).isEqualTo(4);
		assertThat(state.get("joinCode").asText()).isEqualTo("owl");

		state = admin("PATCH", "/api/admin/settings", Map.of("title", "Reading Club")).json();
		assertThat(state.get("phase").asText()).as("not sent, stays").isEqualTo("CLOSED");

		assertThat(admin("PATCH", "/api/admin/settings", Map.of("maxGroupSize", 1)).code()).isEqualTo(400);
		assertThat(admin("PATCH", "/api/admin/settings", Map.of("colour", "red")).code()).isEqualTo(400);
		assertThat(admin("GET", "/api/admin/state", null).json().get("maxGroupSize").asInt()).isEqualTo(4);
	}

	@Test
	public void backupCanBeRestored() throws Exception {
		final String token = register("Ann");
		final Res backup = admin("GET", "/api/admin/backup", null);
		assertThat(backup.code()).isEqualTo(200);
		admin("POST", "/api/admin/reset", null);
		assertThat(admin("GET", "/api/admin/state", null).json().get("participants")).isEmpty();

		final Res restored = call("POST", "/api/admin/restore", "Authorization", ADMIN, MAPPER.readTree(backup.body()));
		assertThat(restored.code()).isEqualTo(200);
		assertThat(user("GET", "/api/me", token, null).json().get("name").asText()).isEqualTo("Ann");

		assertThat(admin("POST", "/api/admin/restore", Map.of("participants", List.of(Map.of("name", "X")))).code())
				.isEqualTo(400);
		assertThat(call("POST", "/api/admin/restore", null, null, MAPPER.readTree(backup.body())).code())
				.isEqualTo(401);
	}

	@Test
	public void newEventKeepsNamesAndSettings() throws Exception {
		final String token = register("Ann");
		user("PUT", "/api/me", token, Map.of("language", "GERMAN"));
		settings(Map.of("maxGroupSize", 4, "phase", "CLOSED", "resultsPublished", true));
		admin("POST", "/api/admin/proposal", null);
		admin("POST", "/api/admin/proposal/accept", null);

		final JsonNode state = admin("POST", "/api/admin/reset?keepNames=true", null).json();

		assertThat(state.get("participants").get(0).get("name").asText()).isEqualTo("Ann");
		assertThat(state.get("participants").get(0).get("token").isNull()).isTrue();
		assertThat(state.get("participants").get(0).get("language").asText()).isEqualTo("BOTH");
		assertThat(state.get("rounds")).isEmpty();
		assertThat(state.get("maxGroupSize").asInt()).isEqualTo(4);
		assertThat(state.get("phase").asText()).isEqualTo("OPEN");
		assertThat(state.get("resultsPublished").asBoolean()).isFalse();
	}

	@Test
	public void groupsCanBeExportedAsCsv() throws Exception {
		register("=Ann");
		register("Bob, Jr.");
		settings(Map.of("phase", "CLOSED"));
		admin("POST", "/api/admin/proposal", null);
		admin("POST", "/api/admin/proposal/accept", null);

		final Res csv = admin("GET", "/api/admin/groups.csv", null);

		assertThat(csv.code()).isEqualTo(200);
		assertThat(csv.body()).contains("Round,Group,Location,Topic,Language,Name").contains("1,A,,,ANY,\"'=Ann\"")
				.contains("\"Bob, Jr.\"");
	}

	@Test
	public void publicAddressIsCheckedAndShared() throws Exception {
		settings(Map.of("baseUrl", " https://laptop.tail1234.ts.net/ "));
		assertThat(user("GET", "/api/event", null, null).json().get("baseUrl").asText())
				.isEqualTo("https://laptop.tail1234.ts.net");
		final Map<String, Object> bad = new java.util.HashMap<>(Map.of("maxGroupSize", 6, "maxEnemies", 3,
				"selfRegistration", true, "phase", "OPEN", "resultsPublished", false, "baseUrl", "laptop"));
		assertThat(admin("PUT", "/api/admin/settings", bad).code()).isEqualTo(400);
	}

	@Test
	public void qrCodeIsSvg() throws Exception {
		final Res qr = call("GET", "/qr.svg?text=https%3A%2F%2Fexample.org%2F", null, null, null);
		assertThat(qr.code()).isEqualTo(200);
		assertThat(qr.body()).startsWith("<svg").contains("<path");
		assertThat(call("GET", "/qr.svg?text=" + "x".repeat(QrCode.MAX_LENGTH + 1), null, null, null).code())
				.isEqualTo(400);
	}

	@Test
	public void errorsFollowTheLanguageOfThePage() throws Exception {
		register("Ann");
		final Res german = call("POST", "/api/register", "X-Lang", "de", Map.of("name", "Ann"));
		assertThat(german.code()).isEqualTo(409);
		assertThat(german.json().get("error").asText()).startsWith("„Ann“ ist schon vergeben.");
		assertThat(user("POST", "/api/register", null, Map.of("name", "Ann")).json().get("error").asText())
				.startsWith("“Ann” is already taken.");
	}

	@Test
	public void timerRunsPausesAndResumes() throws Exception {
		for (final String name : List.of("Ann", "Bob")) {
			register(name);
		}
		settings(Map.of("phase", "CLOSED"));
		admin("POST", "/api/admin/proposal", null);
		admin("POST", "/api/admin/proposal/accept", null);
		assertThat(admin("PUT", "/api/admin/timer", Map.of("round", 2, "minutes", 10)).code()).isEqualTo(400);

		JsonNode state = admin("PUT", "/api/admin/timer", Map.of("round", 1, "minutes", 20)).json();
		assertThat(state.get("rounds").get(0).get("minutes").asInt()).as("the round remembers its length")
				.isEqualTo(20);
		now = now.plusSeconds(5 * 60);
		state = admin("POST", "/api/admin/timer/pause", null).json();
		assertThat(state.get("timer").get("running").asBoolean()).isFalse();
		assertThat(state.get("timer").get("remainingMillis").asLong()).isEqualTo(15 * 60_000L);

		now = now.plusSeconds(60 * 60); // Paused time does not count.
		state = admin("POST", "/api/admin/timer/resume", null).json();
		assertThat(state.get("timer").get("endsAt").asLong()).isEqualTo(now.toEpochMilli() + 15 * 60_000L);
		state = admin("POST", "/api/admin/timer/add", Map.of("minutes", 2)).json();
		assertThat(state.get("timer").get("endsAt").asLong()).isEqualTo(now.toEpochMilli() + 17 * 60_000L);

		final var response = http.send(
				HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + "/api/event")).build(),
				BodyHandlers.ofString());
		assertThat(response.headers().firstValue("X-Server-Time")).hasValue(String.valueOf(now.toEpochMilli()));
		assertThat(MAPPER.readTree(response.body()).get("timer").get("round").asInt()).isEqualTo(1);

		admin("DELETE", "/api/admin/rounds/last", null);
		assertThat(admin("GET", "/api/admin/state", null).json().get("timer").isNull()).as("removed with its round")
				.isTrue();
		assertThat(admin("POST", "/api/admin/timer/pause", null).code()).isEqualTo(409);
	}

	@Test
	public void joinCodeHidesNamesAndIsNeededToJoin() throws Exception {
		final String ann = register("Ann");
		settings(Map.of("joinCode", "Owl-7"));

		JsonNode event = user("GET", "/api/event", null, null).json();
		assertThat(event.get("locked").asBoolean()).isTrue();
		assertThat(event.get("participants")).isEmpty();
		assertThat(user("POST", "/api/register", null, Map.of("name", "Bob")).code()).isEqualTo(400);

		event = call("GET", "/api/event", "X-Join-Code", "owl-7", null).json();
		assertThat(event.get("locked").asBoolean()).as("case is ignored").isFalse();
		assertThat(event.get("participants")).hasSize(1);
		assertThat(call("POST", "/api/register", "X-Join-Code", "OWL-7", Map.of("name", "Bob")).code()).isEqualTo(200);
		assertThat(user("GET", "/api/event", ann, null).json().get("locked").asBoolean())
				.as("people who joined keep access").isFalse();

		for (int i = 0; i < LoginLimiter.MAX_FAILURES; i++) {
			call("GET", "/api/event", "X-Join-Code", "guess" + i, null);
		}
		assertThat(call("GET", "/api/event", "X-Join-Code", "Owl-7", null).code()).as("guessing is blocked")
				.isEqualTo(429);

		final Map<String, Object> bad = new java.util.HashMap<>(Map.of("maxGroupSize", 6, "maxEnemies", 3,
				"selfRegistration", true, "phase", "OPEN", "resultsPublished", false, "joinCode", "a b"));
		assertThat(admin("PUT", "/api/admin/settings", bad).code()).isEqualTo(400);
	}

	@Test
	public void stateSurvivesRestart() throws Exception {
		register("Ann");
		final String name = new Store(dataFile).read(e -> e.participants.get(0).name);
		assertThat(name).isEqualTo("Ann");
	}
}
