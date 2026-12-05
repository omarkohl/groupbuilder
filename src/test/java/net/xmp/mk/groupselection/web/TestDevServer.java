package net.xmp.mk.groupselection.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

import net.xmp.mk.groupselection.web.EventData.ParticipantData;

public class TestDevServer {

	@Test
	public void mockDataLeavesRoomToTryThings() throws Exception {
		final EventData event = DevServer.mockEvent();

		assertThat(event.phase).isEqualTo(EventData.Phase.OPEN);
		assertThat(event.rounds).isEmpty();
		assertThat(event.participants).anyMatch(p -> p.submitted);
		assertThat(event.participants).anyMatch(p -> p.token != null && !p.submitted);
		assertThat(event.participants).anyMatch(p -> p.token == null);
		for (final ParticipantData p : event.participants) {
			assertThat(p.friends).allMatch(id -> event.participantById(id).isPresent()).doesNotContain(p.id);
			assertThat(p.enemies).allMatch(id -> event.participantById(id).isPresent()).doesNotContain(p.id);
		}

		// The data can be saved and grouped.
		final Path folder = Files.createTempDirectory("groupbuilder-dev");
		final Path file = folder.resolve("dev.json");
		new Store(file).replace(event);
		assertThat(GroupingService.proposeNextRound(new Store(file).snapshot(), null, 20).groups).isNotEmpty();
		Files.delete(file);
		Files.delete(folder);
	}
}
