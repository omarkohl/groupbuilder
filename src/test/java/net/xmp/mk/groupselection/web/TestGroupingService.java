package net.xmp.mk.groupselection.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import net.xmp.mk.groupselection.Group;
import net.xmp.mk.groupselection.Participant;
import net.xmp.mk.groupselection.Participant.Language;
import net.xmp.mk.groupselection.RandomDoublesSingleton;
import net.xmp.mk.groupselection.web.EventData.GroupLanguage;
import net.xmp.mk.groupselection.web.EventData.ParticipantData;
import net.xmp.mk.groupselection.web.EventData.Quality;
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
	public void membersAreInAlphabeticalOrderWithoutCase() {
		final EventData event = new EventData();
		for (final String name : List.of("bob", "Cid", "Ärne", "Ann")) {
			person(event, name);
		}

		final RoundData round = GroupingService.proposeNextRound(event);

		assertThat(round.groups.get(0).members).containsExactly("id-Ann", "id-Ärne", "id-bob", "id-Cid");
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

	@Test
	public void groupLanguageFollowsMembers() {
		final EventData event = new EventData();
		person(event, "A").language = Language.GERMAN;
		person(event, "B").language = Language.ENGLISH;
		person(event, "C");

		assertThat(GroupingService.languageOf(event, List.of("id-C"))).isEqualTo(GroupLanguage.ANY);
		assertThat(GroupingService.languageOf(event, List.of("id-A", "id-C"))).isEqualTo(GroupLanguage.GERMAN);
		assertThat(GroupingService.languageOf(event, List.of("id-B", "id-C"))).isEqualTo(GroupLanguage.ENGLISH);
		assertThat(GroupingService.languageOf(event, List.of("id-A", "id-B"))).isEqualTo(GroupLanguage.MIXED);
	}

	@Test
	public void proposedGroupsGetLanguage() {
		final EventData event = new EventData();
		event.maxGroupSize = 2;
		person(event, "A").language = Language.GERMAN;
		person(event, "B").language = Language.GERMAN;
		person(event, "C").language = Language.ENGLISH;
		person(event, "D").language = Language.ENGLISH;

		final RoundData round = GroupingService.proposeNextRound(event);

		assertThat(round.groups).extracting(g -> g.language).containsExactlyInAnyOrder(GroupLanguage.GERMAN,
				GroupLanguage.ENGLISH);
	}

	@Test
	public void oldGroupsWithoutLanguageGetOne() {
		final EventData event = new EventData();
		person(event, "A").language = Language.ENGLISH;
		final RoundData round = new RoundData();
		final EventData.GroupData group = new EventData.GroupData();
		group.members.add("id-A");
		round.groups.add(group);
		event.rounds.add(round);

		GroupingService.fillMissingLanguages(event);

		assertThat(group.language).isEqualTo(GroupLanguage.ENGLISH);
	}

	@Test
	public void qualityCountsMetAndBrokenWishes() {
		final Participant a = new Participant("A");
		final Participant b = new Participant("B");
		final Participant c = new Participant("C");
		a.setLanguage(Language.GERMAN);
		b.setLanguage(Language.ENGLISH);
		a.addFriends(List.of(b));
		a.addEnemies(List.of(c));
		a.addPreferredTopics(List.of("AI"));
		final Group group = new Group(List.of(a, b, c), "AI");

		Quality quality = GroupingService.quality(List.of(group));

		assertThat(quality.avoidBroken).isEqualTo(1);
		assertThat(quality.languageConflicts).isEqualTo(2);
		assertThat(quality.togetherMet).isEqualTo(1);
		assertThat(quality.togetherTotal).isEqualTo(1);
		assertThat(quality.topicMet).isEqualTo(1);
		assertThat(quality.topicTotal).isEqualTo(1);
		assertThat(quality.repeatedPairs).isZero();

		List.of(a, b, c).forEach(p -> p.accountForGroupParticipation(group));
		quality = GroupingService.quality(List.of(group));

		assertThat(quality.repeatedPairs).isEqualTo(3);
		assertThat(quality.topicTotal).as("used topics are no longer preferred").isZero();
	}

	@Test
	public void proposalHasQuality() {
		final EventData event = new EventData();
		event.maxGroupSize = 2;
		person(event, "A").friends.add("id-B");
		person(event, "B");
		person(event, "C");
		person(event, "D");

		final Quality quality = GroupingService.proposeNextRound(event).quality;

		assertThat(quality.togetherMet).isEqualTo(1);
		assertThat(quality.togetherTotal).isEqualTo(1);
	}

	@Test
	public void tryAgainGivesDifferentGrouping() {
		RandomDoublesSingleton.returnRandomNumbers();
		final EventData event = new EventData();
		event.maxGroupSize = 3;
		for (final String name : List.of("A", "B", "C", "D", "E", "F")) {
			person(event, name);
		}
		final RoundData first = GroupingService.proposeNextRound(event, null, 50);

		final RoundData second = GroupingService.proposeNextRound(event, first, 50);

		assertThat(partition(second)).isNotEqualTo(partition(first));
	}

	@Test
	public void moreThanThreeAvoidWishesAreAllUsed() {
		final EventData event = new EventData();
		event.maxGroupSize = 2;
		final ParticipantData a = person(event, "A");
		for (final String name : List.of("B", "C", "D", "E", "F")) {
			person(event, name);
		}
		a.enemies.addAll(List.of("id-B", "id-C", "id-D", "id-E"));

		final RoundData round = GroupingService.proposeNextRound(event);

		assertThat(round.conflicts).isZero();
		assertThat(round.groups).anyMatch(g -> g.members.equals(List.of("id-A", "id-F")));
	}

	@Test
	public void sameInputIgnoresTokens() {
		final EventData a = new EventData();
		person(a, "A");
		final EventData b = new EventData();
		person(b, "A").token = "secret";

		assertThat(GroupingService.sameInput(a, b)).isTrue();
		b.participants.get(0).friends.add("x");
		assertThat(GroupingService.sameInput(a, b)).isFalse();
	}

	@Test
	public void absentPeopleAreLeftOut() {
		final EventData event = new EventData();
		event.maxGroupSize = 2;
		final ParticipantData a = person(event, "A");
		person(event, "B").absent = true;
		person(event, "C");
		a.friends.add("id-B");

		final RoundData round = GroupingService.proposeNextRound(event);

		assertThat(round.groups.stream().flatMap(g -> g.members.stream())).containsExactlyInAnyOrder("id-A", "id-C");
		assertThat(round.quality.togetherTotal).as("wishes about absent people do not count").isZero();
	}

	@Test
	public void lateArrivalJoinsTheBestGroupOfTheLastRound() {
		final EventData event = new EventData();
		event.rounds.add(round(List.of("id-A", "id-B"), List.of("id-C", "id-D", "id-E")));
		event.rounds.add(round(List.of("id-A", "id-B", "id-C"), List.of("id-D", "id-E")));
		person(event, "A");
		person(event, "B");
		person(event, "C");
		person(event, "D").language = Language.ENGLISH;
		person(event, "E");
		final ParticipantData late = person(event, "F");
		late.language = Language.GERMAN;

		GroupingService.addToLastRound(event, "id-F");

		// The second group is smaller, but there F would break the language wish of D.
		final RoundData last = event.rounds.get(1);
		assertThat(last.groups.get(0).members).containsExactly("id-A", "id-B", "id-C", "id-F");
		assertThat(last.groups.get(0).language).isEqualTo(GroupLanguage.GERMAN);
		assertThat(last.quality.languageConflicts).isZero();
		assertThat(event.rounds.get(0).groups.get(0).members).as("earlier rounds stay").hasSize(2);
	}

	@Test
	public void lateArrivalPrefersSmallGroup() {
		final EventData event = new EventData();
		event.rounds.add(round(List.of("id-A", "id-B", "id-C"), List.of("id-D", "id-E")));
		for (final String name : List.of("A", "B", "C", "D", "E", "F")) {
			person(event, name);
		}

		GroupingService.addToLastRound(event, "id-F");

		assertThat(event.rounds.get(0).groups.get(1).members).containsExactly("id-D", "id-E", "id-F");
	}

	@SafeVarargs
	private static RoundData round(final List<String>... groups) {
		final RoundData round = new RoundData();
		for (final List<String> members : groups) {
			final EventData.GroupData group = new EventData.GroupData();
			group.members.addAll(members);
			round.groups.add(group);
		}
		return round;
	}

	private static Set<Set<String>> partition(final RoundData round) {
		return round.groups.stream().map(g -> Set.copyOf(g.members)).collect(Collectors.toSet());
	}
}
