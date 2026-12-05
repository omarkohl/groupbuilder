package net.xmp.mk.groupselection.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import net.xmp.mk.groupselection.RandomDoublesSingleton;
import net.xmp.mk.groupselection.web.EventData.ParticipantData;
import net.xmp.mk.groupselection.web.EventData.RoundData;

public class TestGroupingService {

	@Before
	public void setUp() {
		RandomDoublesSingleton.returnZeroes();
	}

	@After
	public void tearDown() {
		RandomDoublesSingleton.returnRandomNumbers();
	}

	private static ParticipantData person(final EventData event, final String name) {
		final ParticipantData p = new ParticipantData();
		p.id = "id-" + name;
		p.name = name;
		event.participants.add(p);
		return p;
	}

	@Test
	public void everybodyIsPlacedOnceWithIds() {
		final EventData event = new EventData();
		event.maxGroupSize = 2;
		for (final String name : List.of("A", "B", "C", "D")) {
			person(event, name);
		}

		final RoundData round = GroupingService.proposeNextRound(event);

		assertThat(round.groups).hasSize(2);
		assertThat(round.groups.stream().flatMap(g -> g.members.stream()).sorted().collect(Collectors.toList()))
				.containsExactly("id-A", "id-B", "id-C", "id-D");
	}

	@Test
	public void avoidedPeopleAreSeparatedAndCounted() {
		final EventData event = new EventData();
		event.maxGroupSize = 2;
		final ParticipantData a = person(event, "A");
		person(event, "B");
		person(event, "C");
		person(event, "D");
		a.enemies.add("id-B");

		final RoundData round = GroupingService.proposeNextRound(event);

		assertThat(round.conflicts).isZero();
		assertThat(round.groups).noneMatch(g -> g.members.containsAll(List.of("id-A", "id-B")));
	}

	@Test
	public void acceptedRoundsAvoidRepeatedPairs() {
		final EventData event = new EventData();
		event.maxGroupSize = 2;
		for (final String name : List.of("A", "B", "C", "D")) {
			person(event, name);
		}
		final RoundData first = GroupingService.proposeNextRound(event);
		event.rounds.add(first);

		final RoundData second = GroupingService.proposeNextRound(event);

		for (final var group : second.groups) {
			assertThat(first.groups).noneMatch(g -> g.members.containsAll(group.members));
		}
	}

	@Test
	public void unknownTopicsAreIgnored() {
		final EventData event = new EventData();
		event.topics.add("AI");
		final ParticipantData a = person(event, "A");
		a.topics.add("Removed topic");

		final RoundData round = GroupingService.proposeNextRound(event);

		assertThat(round.groups.get(0).topic).isNull();
	}
}
