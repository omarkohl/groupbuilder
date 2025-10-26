package net.xmp.mk.groupselection;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import org.junit.Test;

public class TestGroup {

	@Test
	public void reportHaving0EneimiesInGroup() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		final Participant otherParticipant = new Participant("Bb", Participant.Language.BOTH);
		final Group group = new Group(Arrays.asList(participant, otherParticipant), "Some Topic");

		assertThat(group.mutualEnemiesCount()).isEqualTo(0);
	}

	@Test
	public void reportHaving1EnemyInGroup() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		final Participant otherParticipant = new Participant("Bb", Participant.Language.BOTH);
		participant.addEnemies(Arrays.asList(otherParticipant));
		final Group group = new Group(Arrays.asList(participant, otherParticipant), "Some Topic");

		assertThat(group.mutualEnemiesCount()).isEqualTo(1);
	}

}
