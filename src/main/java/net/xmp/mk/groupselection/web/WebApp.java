package net.xmp.mk.groupselection.web;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import io.javalin.Javalin;
import io.javalin.config.RoutesConfig;
import io.javalin.http.Context;
import io.javalin.http.UnauthorizedResponse;
import io.javalin.security.BasicAuthCredentials;
import net.xmp.mk.groupselection.Participant.Language;
import net.xmp.mk.groupselection.web.EventData.GroupData;
import net.xmp.mk.groupselection.web.EventData.GroupLanguage;
import net.xmp.mk.groupselection.web.EventData.ParticipantData;
import net.xmp.mk.groupselection.web.EventData.Phase;
import net.xmp.mk.groupselection.web.EventData.RoundData;
import net.xmp.mk.groupselection.web.EventData.Timer;

/** Web UI and JSON API that replace the Tally form. */
public final class WebApp {

	private static final Logger LOG = LoggerFactory.getLogger(WebApp.class);
	private static final String ADMIN_USER = "admin";
	private static final String TOKEN_HEADER = "X-Token";
	private static final int MAX_NAME_LENGTH = 60;
	private static final SecureRandom RANDOM = new SecureRandom();

	public record PersonRef(String id, String name, boolean claimed) {
	}

	public record GroupView(String topic, GroupLanguage language, String location, List<PersonRef> members) {
	}

	public record PublicEvent(String title, String description, String baseUrl, List<String> topics, int maxEnemies,
			boolean selfRegistration, Phase phase, boolean resultsPublished, List<PersonRef> participants,
			List<List<GroupView>> results, Timer timer, boolean joinCodeRequired, boolean locked) {
	}

	public record Me(String id, String name, boolean submitted, List<String> friends, List<String> enemies,
			List<String> topics, Language language) {
	}

	public record RegisterRequest(String participantId, String name) {
	}

	public record Preferences(List<String> friends, List<String> enemies, List<String> topics, Language language) {
	}

	public record Settings(String title, String description, List<String> topics, List<String> locations,
			int maxGroupSize, int maxEnemies, boolean selfRegistration, Phase phase, boolean resultsPublished,
			String baseUrl, String joinCode) {
	}

	public record NamesRequest(List<String> names) {
	}

	public record RenameRequest(String name) {
	}

	public record PresenceRequest(List<String> ids, boolean here) {
	}

	public record TimerRequest(int round, int minutes) {
	}

	private static final ObjectMapper JSON = new ObjectMapper();

	private WebApp() {
	}

	public static void main(final String[] args) {
		final int port = Integer.parseInt(env("PORT", "8080"));
		final Path dataFile = Path.of(env("DATA_FILE", "data/groupbuilder.json"));
		String password = env("ADMIN_PASSWORD", "");
		if (password.isBlank()) {
			password = newSecret().substring(0, 16);
			LOG.warn("ADMIN_PASSWORD is not set. Generated admin password: {}", password);
		}
		LOG.info("Data file: {}", dataFile.toAbsolutePath());
		create(new Store(dataFile), password).start(port);
	}

	private static String env(final String name, final String fallback) {
		final String value = System.getenv(name);
		return value == null ? fallback : value;
	}

	public static Javalin create(final Store store, final String adminPassword) {
		return create(store, adminPassword, Clock.systemUTC());
	}

	static Javalin create(final Store store, final String adminPassword, final Clock clock) {
		return create(store, adminPassword, clock, jarFiles());
	}

	static Javalin create(final Store store, final String adminPassword, final Clock clock, final WebFiles files) {
		final LoginLimiter limiter = new LoginLimiter(clock);
		final LoginLimiter codeLimiter = new LoginLimiter(clock);
		return Javalin.create(config -> {
			config.startup.showJavalinBanner = false;
			registerRoutes(config.routes, store, adminPassword, limiter, codeLimiter, clock, files);
		});
	}

	/** The files of the pages, by name, for example "index.html". */
	@FunctionalInterface
	interface WebFiles {
		String get(String name);
	}

	private static final List<String> WEB_FILES = List.of("index.html", "present.html", "admin.html", "app.css",
			"app.js", "de.js");

	/** The files in the jar, read once. A missing file stops the start. */
	static WebFiles jarFiles() {
		final Map<String, String> files = new HashMap<>();
		for (final String name : WEB_FILES) {
			files.put(name, resource("web/" + name));
		}
		return files::get;
	}

	/** The files in a folder, read on each request: for development, a change shows after a reload. */
	static WebFiles folderFiles(final Path folder) {
		return name -> {
			try {
				return Files.readString(folder.resolve(name));
			} catch (final IOException e) {
				throw new UncheckedIOException(e);
			}
		};
	}

	private static void registerRoutes(final RoutesConfig app, final Store store, final String adminPassword,
			final LoginLimiter limiter, final LoginLimiter codeLimiter, final Clock clock, final WebFiles files) {

		app.exception(UserError.class, (e, ctx) -> ctx.status(e.status).json(Map.of("error", Messages
				.text(Messages.language(ctx.header("X-Lang"), ctx.header("Accept-Language")), e.text, e.params))));
		app.exception(IllegalArgumentException.class,
				(e, ctx) -> ctx.status(400).json(Map.of("error", e.getMessage())));
		app.exception(IllegalStateException.class, (e, ctx) -> ctx.status(409).json(Map.of("error", e.getMessage())));

		// The pages use the server time for countdowns, so that a wrong clock on a phone does not matter.
		app.before("/api/*", ctx -> ctx.header("X-Server-Time", String.valueOf(clock.millis())));
		app.before("/admin", ctx -> requireAdmin(ctx, adminPassword, limiter));
		app.before("/api/admin/*", ctx -> requireAdmin(ctx, adminPassword, limiter));

		app.get("/", ctx -> ctx.html(files.get("index.html")));
		// Presenter mode: shows the published groups to everyone, for example on a projector.
		app.get("/present", ctx -> ctx.html(files.get("present.html")));
		app.get("/admin", ctx -> ctx.html(files.get("admin.html")));
		app.get("/app.css", ctx -> ctx.contentType("text/css; charset=utf-8").result(files.get("app.css")));
		app.get("/qr.svg", ctx -> {
			ctx.header("Cache-Control", "max-age=3600");
			ctx.contentType("image/svg+xml").result(QrCode.svg(ctx.queryParam("text")));
		});
		app.get("/de.js", ctx -> ctx.contentType("text/javascript; charset=utf-8").result(files.get("de.js")));
		app.get("/app.js", ctx -> ctx.contentType("text/javascript; charset=utf-8").result(files.get("app.js")));

		// Participants
		app.get("/api/event",
				ctx -> ctx.json(store.read(event -> publicEvent(event, unlocked(event, ctx, codeLimiter)))));
		app.post("/api/register", ctx -> {
			final RegisterRequest request = ctx.bodyAsClass(RegisterRequest.class);
			ctx.json(Map.of("token", store.update(event -> {
				if (!unlocked(event, ctx, codeLimiter)) {
					throw UserError.bad("Please enter the join code. You find it on the screen in the room.");
				}
				return register(event, request);
			})));
		});
		app.get("/api/me", ctx -> ctx.json(store.read(event -> toMe(me(event, ctx)))));
		app.put("/api/me", ctx -> {
			final Preferences prefs = ctx.bodyAsClass(Preferences.class);
			ctx.json(store.update(event -> toMe(savePreferences(event, me(event, ctx), prefs))));
		});

		app.post("/api/me/release", ctx -> {
			store.update(event -> {
				final ParticipantData me = me(event, ctx);
				if (event.phase != Phase.OPEN) {
					throw UserError.conflict("The form is closed. Ask the organizer to free your name.");
				}
				release(me, true);
				return me;
			});
			ctx.json(Map.of());
		});

		// Admin
		app.get("/api/admin/state", ctx -> ctx.json(store.read(event -> event)));
		app.put("/api/admin/settings", ctx -> {
			final Settings settings = ctx.bodyAsClass(Settings.class);
			ctx.json(store.update(event -> applySettings(event, settings)));
		});
		// Changes only the settings in the body. The others stay as they are now on the server: the admin page can
		// be some seconds old, or another admin changed them.
		app.patch("/api/admin/settings", ctx -> {
			final JsonNode changes = ctx.bodyAsClass(JsonNode.class);
			if (!changes.isObject()) {
				throw new IllegalArgumentException("Expected an object with the settings to change");
			}
			ctx.json(store.update(event -> {
				final ObjectNode merged = JSON.valueToTree(settingsOf(event));
				changes.properties().forEach(change -> {
					if (!merged.has(change.getKey())) {
						throw new IllegalArgumentException("Unknown setting: " + change.getKey());
					}
					merged.set(change.getKey(), change.getValue());
				});
				return applySettings(event, JSON.convertValue(merged, Settings.class));
			}));
		});
		app.post("/api/admin/participants", ctx -> {
			final NamesRequest request = ctx.bodyAsClass(NamesRequest.class);
			ctx.json(store.update(event -> {
				for (final String name : request.names() == null ? List.<String>of() : request.names()) {
					if (!name.isBlank() && event.participantByName(name).isEmpty()) {
						addParticipant(event, name);
					}
				}
				return event;
			}));
		});
		app.put("/api/admin/participants/{id}", ctx -> {
			final RenameRequest request = ctx.bodyAsClass(RenameRequest.class);
			ctx.json(store.update(event -> {
				final ParticipantData participant = participant(event, ctx.pathParam("id"));
				final String name = validName(request.name());
				event.participantByName(name).filter(p -> p != participant).ifPresent(p -> {
					throw UserError.bad("The name “{name}” is already used.", "name", name);
				});
				participant.name = name;
				return event;
			}));
		});
		app.delete("/api/admin/participants/{id}", ctx -> ctx.json(store.update(event -> {
			final String id = participant(event, ctx.pathParam("id")).id;
			event.participants.removeIf(p -> p.id.equals(id));
			for (final ParticipantData other : event.participants) {
				other.friends.remove(id);
				other.enemies.remove(id);
			}
			if (event.proposal != null) {
				event.proposal.groups.forEach(g -> g.members.remove(id));
			}
			return event;
		})));
		app.put("/api/admin/presence", ctx -> {
			final PresenceRequest request = ctx.bodyAsClass(PresenceRequest.class);
			ctx.json(store.update(event -> {
				for (final String id : request.ids() == null ? List.<String>of() : request.ids()) {
					setPresence(event, participant(event, id), request.here());
				}
				return event;
			}));
		});
		// These two choose the people on the server, at the moment of the click. A list from the admin page can be
		// some seconds old: somebody who answered in this time must not be marked as not here.
		app.put("/api/admin/presence/all", ctx -> ctx.json(store.update(event -> {
			event.participants.forEach(p -> setPresence(event, p, true));
			return event;
		})));
		app.put("/api/admin/presence/unanswered", ctx -> ctx.json(store.update(event -> {
			event.participants.stream().filter(p -> !p.submitted).forEach(p -> setPresence(event, p, false));
			return event;
		})));
		app.post("/api/admin/participants/{id}/late", ctx -> ctx.json(store.update(event -> {
			final ParticipantData participant = participant(event, ctx.pathParam("id"));
			participant.absent = false;
			GroupingService.addToLastRound(event, participant.id);
			return event;
		})));
		app.post("/api/admin/participants/{id}/release", ctx -> ctx.json(store.update(event -> {
			release(participant(event, ctx.pathParam("id")), "true".equals(ctx.queryParam("clearAnswers")));
			return event;
		})));
		app.post("/api/admin/proposal", ctx -> {
			// The search takes some seconds. Do it on a copy, so that other requests do not wait.
			final EventData snapshot = store.snapshot();
			if (snapshot.participants.stream().allMatch(p -> p.absent)) {
				throw UserError.conflict("Nobody is here.");
			}
			// "Try again" asks for a grouping that differs from the current proposal.
			final RoundData proposal = GroupingService.proposeNextRound(snapshot, snapshot.proposal);
			ctx.json(store.update(event -> {
				if (!GroupingService.sameInput(snapshot, event)) {
					throw UserError.conflict("The participants or rounds changed. Please try again.");
				}
				event.proposal = proposal;
				return event;
			}));
		});
		app.delete("/api/admin/proposal", ctx -> ctx.json(store.update(event -> {
			event.proposal = null;
			return event;
		})));
		app.post("/api/admin/proposal/accept", ctx -> ctx.json(store.update(event -> {
			if (event.proposal == null) {
				throw UserError.conflict("There is no proposal to accept.");
			}
			event.rounds.add(event.proposal);
			event.proposal = null;
			return event;
		})));
		app.delete("/api/admin/rounds/last", ctx -> ctx.json(store.update(event -> {
			if (event.rounds.isEmpty()) {
				throw UserError.conflict("There is no round to remove.");
			}
			event.rounds.remove(event.rounds.size() - 1);
			if (event.timer != null && event.timer.round > event.rounds.size()) {
				event.timer = null;
			}
			return event;
		})));
		app.post("/api/admin/reset", ctx -> {
			if ("true".equals(ctx.queryParam("keepNames"))) {
				ctx.json(store.update(WebApp::newEventWithSameNames));
			} else {
				store.replace(new EventData());
				ctx.json(store.read(event -> event));
			}
		});
		// Timer of a round
		app.put("/api/admin/timer", ctx -> {
			final TimerRequest request = ctx.bodyAsClass(TimerRequest.class);
			ctx.json(store.update(event -> {
				if (request.round() < 1 || request.round() > event.rounds.size()) {
					throw UserError.bad("There is no round {n}.", "n", request.round());
				}
				final int minutes = validMinutes(request.minutes());
				event.rounds.get(request.round() - 1).minutes = minutes;
				event.timer = new Timer();
				event.timer.round = request.round();
				event.timer.running = true;
				event.timer.endsAt = clock.millis() + minutes * 60_000L;
				return event;
			}));
		});
		app.post("/api/admin/timer/pause", ctx -> ctx.json(store.update(event -> {
			final Timer timer = timer(event);
			timer.remainingMillis = timer.remaining(clock.millis());
			timer.running = false;
			return event;
		})));
		app.post("/api/admin/timer/resume", ctx -> ctx.json(store.update(event -> {
			final Timer timer = timer(event);
			if (!timer.running) {
				timer.endsAt = clock.millis() + timer.remainingMillis;
				timer.running = true;
			}
			return event;
		})));
		app.post("/api/admin/timer/add", ctx -> {
			final TimerRequest request = ctx.bodyAsClass(TimerRequest.class);
			ctx.json(store.update(event -> {
				final Timer timer = timer(event);
				final long now = clock.millis();
				final long remaining = Math.max(0, timer.remaining(now) + request.minutes() * 60_000L);
				timer.remainingMillis = remaining;
				timer.endsAt = now + remaining;
				return event;
			}));
		});
		app.delete("/api/admin/timer", ctx -> ctx.json(store.update(event -> {
			event.timer = null;
			return event;
		})));

		app.get("/api/admin/backup", ctx -> {
			ctx.header("Content-Disposition",
					"attachment; filename=\"groupbuilder-backup-" + LocalDate.now() + ".json\"");
			ctx.json(store.read(event -> event));
		});
		app.post("/api/admin/restore", ctx -> {
			final EventData data;
			try {
				data = ctx.bodyAsClass(EventData.class);
			} catch (final RuntimeException e) {
				throw UserError.bad("This is not a backup file of this app.");
			}
			validateBackup(data);
			GroupingService.fillMissingLanguages(data);
			store.replace(data);
			ctx.json(store.read(event -> event));
		});
		app.get("/api/admin/groups.csv", ctx -> {
			ctx.header("Content-Disposition", "attachment; filename=\"groups-" + LocalDate.now() + ".csv\"");
			ctx.contentType("text/csv; charset=utf-8").result(store.read(WebApp::groupsCsv));
		});
	}

	/** Clears answers, rounds and claimed names, but keeps the settings and the list of names. */
	private static EventData newEventWithSameNames(final EventData event) {
		for (final ParticipantData participant : event.participants) {
			release(participant, true);
			participant.absent = false;
		}
		event.rounds = new ArrayList<>();
		event.proposal = null;
		event.timer = null;
		event.phase = Phase.OPEN;
		event.resultsPublished = false;
		return event;
	}

	private static void validateBackup(final EventData data) {
		if (data == null || data.participants == null || data.rounds == null || data.topics == null) {
			throw UserError.bad("This is not a backup file of this app.");
		}
		final Set<String> ids = new HashSet<>();
		for (final ParticipantData p : data.participants) {
			if (p.id == null || p.name == null || !ids.add(p.id)) {
				throw UserError.bad("The backup file is damaged: participant ids are missing or not unique.");
			}
		}
	}

	/** One line for each person in each round, for a spreadsheet. */
	static String groupsCsv(final EventData event) {
		final StringBuilder csv = new StringBuilder("\uFEFFRound,Group,Location,Topic,Language,Name\r\n");
		for (int r = 0; r < event.rounds.size(); r++) {
			final List<GroupData> groups = event.rounds.get(r).groups;
			for (int g = 0; g < groups.size(); g++) {
				final GroupData group = groups.get(g);
				for (final String id : group.members) {
					final String name = event.participantById(id).map(p -> p.name).orElse("(removed)");
					csv.append(r + 1).append(',').append((char) ('A' + g)).append(',')
							.append(csvField(event.locationOf(g))).append(',').append(csvField(group.topic)).append(',')
							.append(group.language == null ? "" : group.language).append(',').append(csvField(name))
							.append("\r\n");
				}
			}
		}
		return csv.toString();
	}

	private static String csvField(final String value) {
		if (value == null) {
			return "";
		}
		// A leading = + - @ would make spreadsheets run the cell as a formula.
		final String safe = value.matches("^[=+\\-@].*") ? "'" + value : value;
		return "\"" + safe.replace("\"", "\"\"") + "\"";
	}

	private static void requireAdmin(final Context ctx, final String adminPassword, final LoginLimiter limiter) {
		final String client = clientAddress(ctx);
		final Duration wait = limiter.waitTime(client);
		if (!wait.isZero() && !wait.isNegative()) {
			ctx.header("Retry-After", String.valueOf(wait.toSeconds() + 1));
			throw UserError.tooMany("Too many wrong passwords. Try again in {minutes} minutes.", "minutes",
					wait.toMinutes() + 1);
		}
		final BasicAuthCredentials credentials = ctx.basicAuthCredentials();
		if (credentials != null && ADMIN_USER.equals(credentials.getUsername())
				&& MessageDigest.isEqual(credentials.getPassword().getBytes(StandardCharsets.UTF_8),
						adminPassword.getBytes(StandardCharsets.UTF_8))) {
			limiter.succeeded(client);
			return;
		}
		if (credentials != null) {
			limiter.failed(client);
			LOG.warn("Wrong admin password from {}", client);
		}
		ctx.header("WWW-Authenticate", "Basic realm=\"GroupBuilder admin\", charset=\"UTF-8\"");
		throw new UnauthorizedResponse();
	}

	/**
	 * The address of the client. Behind Tailscale or Docker, every request comes from the proxy, so the last
	 * X-Forwarded-For entry is used: the nearest proxy sets it.
	 */
	private static String clientAddress(final Context ctx) {
		final String forwarded = ctx.header("X-Forwarded-For");
		if (forwarded != null && !forwarded.isBlank()) {
			final String[] parts = forwarded.split(",");
			return parts[parts.length - 1].trim();
		}
		return ctx.ip();
	}

	/**
	 * The event as participants see it. Without the join code (if one is set), names and groups are hidden, so
	 * strangers with the link learn nothing.
	 */
	static PublicEvent publicEvent(final EventData event, final boolean unlocked) {
		final List<PersonRef> people = unlocked
				? event.participants.stream().map(p -> new PersonRef(p.id, p.name, p.token != null))
						.collect(Collectors.toList())
				: List.of();
		List<List<GroupView>> results = null;
		if (event.resultsPublished && unlocked) {
			final Map<String, String> names = new HashMap<>();
			event.participants.forEach(p -> names.put(p.id, p.name));
			results = new ArrayList<>();
			for (final RoundData round : event.rounds) {
				final List<GroupView> groups = new ArrayList<>();
				for (int g = 0; g < round.groups.size(); g++) {
					final GroupData group = round.groups.get(g);
					groups.add(new GroupView(group.topic, group.language, event.locationOf(g),
							group.members.stream().filter(names::containsKey)
									.map(id -> new PersonRef(id, names.get(id), true)).collect(Collectors.toList())));
				}
				results.add(groups);
			}
		}
		return new PublicEvent(event.title, event.description, event.baseUrl, event.topics, event.maxEnemies,
				event.selfRegistration, event.phase, event.resultsPublished, people, results, event.timer,
				!event.joinCode.isEmpty(), !unlocked);
	}

	private static String register(final EventData event, final RegisterRequest request) {
		if (event.phase != Phase.OPEN) {
			throw UserError.conflict("Registration is closed.");
		}
		final ParticipantData participant;
		if (request.participantId() != null && !request.participantId().isBlank()) {
			participant = participant(event, request.participantId());
		} else {
			final String name = validName(request.name());
			final var existing = event.participantByName(name);
			if (existing.isPresent()) {
				participant = existing.get();
			} else if (event.selfRegistration) {
				participant = addParticipant(event, name);
			} else {
				throw UserError.bad("Please choose your name from the list.");
			}
		}
		if (participant.token != null) {
			throw UserError.conflict(
					"“{name}” is already taken. If this is you, open your personal link. If not, ask the organizer to free the name.",
					"name", participant.name);
		}
		participant.token = newSecret();
		return participant.token;
	}

	/** Frees the name, so that somebody can pick it again. */
	private static void release(final ParticipantData participant, final boolean clearAnswers) {
		participant.token = null;
		if (clearAnswers) {
			participant.friends = new ArrayList<>();
			participant.enemies = new ArrayList<>();
			participant.topics = new ArrayList<>();
			participant.language = Language.BOTH;
			participant.submitted = false;
		}
	}

	private static ParticipantData addParticipant(final EventData event, final String name) {
		final ParticipantData participant = new ParticipantData();
		participant.id = UUID.randomUUID().toString();
		participant.name = validName(name);
		event.participants.add(participant);
		return participant;
	}

	private static ParticipantData me(final EventData event, final Context ctx) {
		return event.participantByToken(ctx.header(TOKEN_HEADER)).orElseThrow(UnauthorizedResponse::new);
	}

	private static Me toMe(final ParticipantData p) {
		return new Me(p.id, p.name, p.submitted, p.friends, p.enemies, p.topics, p.language);
	}

	private static ParticipantData savePreferences(final EventData event, final ParticipantData me,
			final Preferences prefs) {
		if (event.phase != Phase.OPEN) {
			throw UserError.conflict("The form is closed. You can no longer change your answers.");
		}
		final List<String> friends = validIds(event, me, prefs.friends());
		final List<String> enemies = validIds(event, me, prefs.enemies());
		if (enemies.size() > event.maxEnemies) {
			throw UserError.bad("You can choose at most {n} people to avoid.", "n", event.maxEnemies);
		}
		if (friends.stream().anyMatch(enemies::contains)) {
			throw UserError.bad("A person cannot be in both lists.");
		}
		final Set<String> topics = new LinkedHashSet<>(prefs.topics() == null ? List.of() : prefs.topics());
		if (!event.topics.containsAll(topics)) {
			throw UserError.bad("Unknown topic.");
		}
		me.friends = friends;
		me.enemies = enemies;
		me.topics = new ArrayList<>(topics);
		me.language = prefs.language() == null ? Language.BOTH : prefs.language();
		me.submitted = true;
		return me;
	}

	private static List<String> validIds(final EventData event, final ParticipantData me, final List<String> ids) {
		final Set<String> result = new LinkedHashSet<>(ids == null ? List.of() : ids);
		for (final String id : result) {
			if (id.equals(me.id) || event.participantById(id).isEmpty()) {
				throw UserError.bad("Unknown participant.");
			}
		}
		return new ArrayList<>(result);
	}

	private static Settings settingsOf(final EventData event) {
		return new Settings(event.title, event.description, event.topics, event.locations, event.maxGroupSize,
				event.maxEnemies, event.selfRegistration, event.phase, event.resultsPublished, event.baseUrl,
				event.joinCode);
	}

	private static EventData applySettings(final EventData event, final Settings settings) {
		if (settings.maxGroupSize() < 2) {
			throw UserError.bad("The maximum group size must be at least 2.");
		}
		if (settings.maxEnemies() < 0) {
			throw UserError.bad("The maximum number of people to avoid must not be negative.");
		}
		event.title = settings.title() == null || settings.title().isBlank()
				? "Group Selection"
				: settings.title().trim();
		event.description = settings.description() == null ? "" : settings.description().trim();
		event.topics = new ArrayList<>(
				cleanLines(settings.topics()).stream().collect(Collectors.toCollection(LinkedHashSet::new)));
		event.locations = cleanLines(settings.locations());
		event.maxGroupSize = settings.maxGroupSize();
		event.maxEnemies = settings.maxEnemies();
		event.selfRegistration = settings.selfRegistration();
		event.phase = settings.phase() == null ? Phase.OPEN : settings.phase();
		event.resultsPublished = settings.resultsPublished();
		event.baseUrl = validBaseUrl(settings.baseUrl());
		event.joinCode = settings.joinCode() == null ? "" : settings.joinCode().trim();
		if (event.joinCode.length() > 30 || !event.joinCode.matches("[\\p{L}\\p{N}-]*")) {
			throw UserError.bad("The join code may only have letters, digits and “-”, at most 30.");
		}
		return event;
	}

	/**
	 * True if the request may see names and groups: no join code is set, the person has joined (token), or the
	 * X-Join-Code header is right. Wrong codes count like wrong passwords, so that nobody can try all codes.
	 */
	private static boolean unlocked(final EventData event, final Context ctx, final LoginLimiter codeLimiter) {
		if (event.joinCode.isEmpty() || event.participantByToken(ctx.header(TOKEN_HEADER)).isPresent()) {
			return true;
		}
		final String code = ctx.header("X-Join-Code");
		if (code == null || code.isBlank()) {
			return false;
		}
		final String client = clientAddress(ctx);
		final Duration wait = codeLimiter.waitTime(client);
		if (!wait.isZero() && !wait.isNegative()) {
			throw UserError.tooMany("Too many wrong codes. Try again in {minutes} minutes.", "minutes",
					wait.toMinutes() + 1);
		}
		if (event.codeMatches(code)) {
			return true;
		}
		codeLimiter.failed(client);
		return false;
	}

	private static Timer timer(final EventData event) {
		if (event.timer == null) {
			throw UserError.conflict("There is no timer.");
		}
		return event.timer;
	}

	private static int validMinutes(final int minutes) {
		if (minutes < 1 || minutes > 600) {
			throw UserError.bad("Please enter 1 to 600 minutes.");
		}
		return minutes;
	}

	private static List<String> cleanLines(final List<String> lines) {
		return (lines == null ? List.<String>of() : lines).stream().map(String::trim).filter(t -> !t.isEmpty())
				.collect(Collectors.toList());
	}

	private static String validBaseUrl(final String baseUrl) {
		final String url = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
		if (url.isEmpty()) {
			return "";
		}
		try {
			final URI uri = new URI(url);
			if (!"http".equals(uri.getScheme()) && !"https".equals(uri.getScheme()) || uri.getHost() == null
					|| uri.getQuery() != null || uri.getFragment() != null) {
				throw new URISyntaxException(url, "not an http address");
			}
		} catch (final URISyntaxException e) {
			throw UserError.bad(
					"The public address must start with https:// or http://, for example https://laptop.tail1234.ts.net.");
		}
		return url;
	}

	private static ParticipantData participant(final EventData event, final String id) {
		return event.participantById(id).orElseThrow(() -> UserError.bad("Unknown participant."));
	}

	private static String validName(final String name) {
		final String trimmed = name == null ? "" : name.trim().replaceAll("\\s+", " ");
		if (trimmed.isEmpty() || trimmed.length() > MAX_NAME_LENGTH) {
			throw UserError.bad("Please enter a name with 1 to {max} characters.", "max", MAX_NAME_LENGTH);
		}
		return trimmed;
	}

	/** People who are not here are also taken out of the proposal. */
	private static void setPresence(final EventData event, final ParticipantData p, final boolean here) {
		p.absent = !here;
		if (!here && event.proposal != null) {
			event.proposal.groups.forEach(g -> g.members.remove(p.id));
		}
	}

	private static String newSecret() {
		final byte[] bytes = new byte[24];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private static String resource(final String path) {
		try (InputStream in = WebApp.class.getClassLoader().getResourceAsStream(path)) {
			if (in == null) {
				throw new IllegalStateException("Missing resource " + path);
			}
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (final IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
