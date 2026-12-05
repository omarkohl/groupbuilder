package net.xmp.mk.groupselection.web;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** Blocks a client after too many wrong admin passwords, to stop password guessing. */
public class LoginLimiter {

	static final int MAX_FAILURES = 10;
	static final Duration WINDOW = Duration.ofMinutes(15);

	private final Clock clock;
	private final Map<String, Deque<Long>> failures = new HashMap<>();

	public LoginLimiter(final Clock clock) {
		this.clock = clock;
	}

	/** Returns how long the client must wait, or zero if it may try. */
	public synchronized Duration waitTime(final String client) {
		final Deque<Long> times = recent(client);
		if (times.size() < MAX_FAILURES) {
			return Duration.ZERO;
		}
		return Duration.ofMillis(times.peekFirst() + WINDOW.toMillis() - clock.millis());
	}

	public synchronized void failed(final String client) {
		recent(client).addLast(clock.millis());
	}

	public synchronized void succeeded(final String client) {
		failures.remove(client);
	}

	private Deque<Long> recent(final String client) {
		final long oldest = clock.millis() - WINDOW.toMillis();
		// Forget clients without recent failures, so that the map does not grow forever.
		failures.values().forEach(d -> d.removeIf(t -> t <= oldest));
		failures.values().removeIf(Deque::isEmpty);
		return failures.computeIfAbsent(client, c -> new ArrayDeque<>());
	}
}
