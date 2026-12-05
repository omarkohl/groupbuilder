package net.xmp.mk.groupselection.web;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import net.xmp.mk.groupselection.Participant.Language;
import net.xmp.mk.groupselection.web.EventData.ParticipantData;

/**
 * Starts the app for manual tests ("make dev"): with mock data, the admin password "dev", and the pages read from
 * src/main/resources/web on each request, so that a change shows after a reload. With the argument "--keep", the data
 * of the last run stays.
 */
public final class DevServer {

	static final String ADMIN_PASSWORD = "dev";

	private static final List<String> NAMES = List.of("Ann", "Bob", "Cid", "Dana", "Eli", "Fay", "Gus", "Hana", "Ivo",
			"Jun", "Kim", "Lea", "Max", "Noor", "Ola", "Pia", "Quinn", "Rosa");
	/** The first people filled out the form. */
	private static final int SUBMITTED = 12;
	/** The next people chose their name, but did not answer yet. The rest are names that nobody chose. */
	private static final int CLAIMED = 3;

	private DevServer() {
	}

	public static void main(final String[] args) {
		final int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
		final Path dataFile = Path.of("data/dev.json");
		final Store store = new Store(dataFile);
		final boolean keep = List.of(args).contains("--keep") && Files.exists(dataFile);
		if (!keep) {
			store.replace(mockEvent());
		}
		WebApp.create(store, ADMIN_PASSWORD, Clock.systemUTC(), WebApp.folderFiles(Path.of("src/main/resources/web")))
				.start(port);

		final String base = "http://localhost:" + port;
		System.out.println();
		System.out.println("Data:        " + dataFile.toAbsolutePath() + (keep ? " (kept)" : " (new mock data)"));
		System.out.println("Admin:       " + base + "/admin  (user: any, password: " + ADMIN_PASSWORD + ")");
		System.out.println("Projector:   " + base + "/present");
		System.out.println("Participant: " + base + "/  or as a person:");
		store.read(event -> {
			event.participants.stream().filter(p -> p.token != null)
					.forEach(p -> System.out.printf("  %-6s %s%s/?token=%s%n", p.name,
							p.submitted ? (p.absent ? "(not here) " : "") : "(no answers) ", base, p.token));
			return null;
		});
	}

	/** An open event: some people answered, some only chose their name, some names are free. No groups yet. */
	static EventData mockEvent() {
		final Random random = new Random(42);
		final EventData event = new EventData();
		event.title = "Dev Reading Club";
		event.description = "Mock data for manual tests. Change anything you like.";
		event.topics = new ArrayList<>(List.of("Climate change", "AI safety", "Fertility", "Housing"));
		event.locations = new ArrayList<>(List.of("Kitchen", "Garden", "Library", "Room 2.14"));
		event.maxGroupSize = 4;

		for (final String name : NAMES) {
			final ParticipantData p = new ParticipantData();
			p.id = "dev-" + name.toLowerCase(Locale.ROOT);
			p.name = name;
			event.participants.add(p);
		}
		for (int i = 0; i < SUBMITTED + CLAIMED; i++) {
			final ParticipantData p = event.participants.get(i);
			p.token = p.id + "-token";
			if (i >= SUBMITTED) {
				continue;
			}
			p.submitted = true;
			p.friends.addAll(others(event, p, random.nextInt(3), random));
			final List<String> enemies = others(event, p, random.nextInt(4) == 0 ? 1 : 0, random);
			enemies.removeAll(p.friends);
			p.enemies.addAll(enemies);
			p.topics.addAll(pick(event.topics, random.nextInt(3), random));
			p.language = random.nextInt(4) == 0
					? (random.nextBoolean() ? Language.GERMAN : Language.ENGLISH)
					: Language.BOTH;
		}
		// Somebody who said they would come, but did not.
		event.participants.get(SUBMITTED - 1).absent = true;
		return event;
	}

	private static List<String> others(final EventData event, final ParticipantData self, final int count,
			final Random random) {
		final List<String> ids = new ArrayList<>(event.participants.stream().map(p -> p.id).toList());
		ids.remove(self.id);
		return pick(ids, count, random);
	}

	private static List<String> pick(final List<String> from, final int count, final Random random) {
		final List<String> copy = new ArrayList<>(from);
		final List<String> result = new ArrayList<>();
		for (int i = 0; i < count && !copy.isEmpty(); i++) {
			result.add(copy.remove(random.nextInt(copy.size())));
		}
		return result;
	}
}
