package net.xmp.mk.groupselection.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.Test;

public class TestLoginLimiter {

	private Instant now = Instant.parse("2026-01-01T10:00:00Z");
	private final Clock clock = new Clock() {
		@Override
		public Instant instant() {
			return now;
		}

		@Override
		public ZoneOffset getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(final java.time.ZoneId zone) {
			return this;
		}
	};

	@Test
	public void blocksAfterTooManyFailuresUntilTheyExpire() {
		final LoginLimiter limiter = new LoginLimiter(clock);
		for (int i = 0; i < LoginLimiter.MAX_FAILURES; i++) {
			assertThat(limiter.waitTime("a")).isZero();
			limiter.failed("a");
			now = now.plusSeconds(1);
		}
		assertThat(limiter.waitTime("a")).isPositive();
		assertThat(limiter.waitTime("b")).as("other clients are not blocked").isZero();

		now = now.plus(LoginLimiter.WINDOW);
		assertThat(limiter.waitTime("a")).isZero();
	}

	@Test
	public void successClearsFailures() {
		final LoginLimiter limiter = new LoginLimiter(clock);
		for (int i = 0; i < LoginLimiter.MAX_FAILURES - 1; i++) {
			limiter.failed("a");
		}
		limiter.succeeded("a");
		limiter.failed("a");
		assertThat(limiter.waitTime("a")).isEqualTo(Duration.ZERO);
	}
}
