package net.xmp.mk.groupselection;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import org.assertj.core.data.Offset;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;

public class TestParticipant {

	private static final double WEIGHT1 = .1;

	private static final double WEIGHT2 = .2;

	private static final double WEIGHT3 = .3;

	@Before
	public void before() {
		RandomDoublesSingleton.returnElementsFromList(Arrays.asList(WEIGHT1, WEIGHT2, WEIGHT3, .5, .5, .5, .5, .5));
	}

	@AfterClass
	public static void afterClass() {
		RandomDoublesSingleton.returnRandomNumbers();
	}

	@Test
	public void savesItsName() {
		final String name = "Aa";
		final Participant participant = new Participant(name, Participant.Language.BOTH);

		assertThat(participant.name()).isEqualTo(name);
	}

	@Test
	public void usesItsRandomWeight() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));

		assertThat(participant.weight("", Collections.emptySet(), Collections.emptySet(), 3)).isCloseTo(WEIGHT1, Offset.offset(1e-14));
	}

	@Test
	public void matchingTopicAdds5TwoWeight() {
		final String topic = "Some Topic";
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList(topic));

		assertThat(participant.weight(topic, Collections.emptySet(), Collections.emptySet(), 3)).isCloseTo(WEIGHT1 + Participant.TOPIC_WEIGHT,
				Offset.offset(1e-14));
	}

	@Test
	public void havingNoTopicIsAsGoodAsHavingAMatchingTopic() {
		final String topic = "Some Topic";
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);

		assertThat(participant.weight(topic, Collections.emptySet(), Collections.emptySet(), 3)).isCloseTo(WEIGHT1 + Participant.TOPIC_WEIGHT,
				Offset.offset(1e-14));
	}

	@Test
	public void additionalTopicReducedWeightByOneTenth() {
		final String topic = "Some Topic";
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList(topic, "adittional topic"));

		assertThat(participant.weight(topic, Collections.emptySet(), Collections.emptySet(), 3))
				.isCloseTo(WEIGHT1 + Participant.TOPIC_WEIGHT - .1, Offset.offset(1e-14));
	}

	@Test
	public void threeAdditionalTopicsReducedWeightByZeroPoint15() {
		final String topic = "Some Topic";
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList(topic, "adittional topic", "adittional topi2", "adittional topi3"));

		assertThat(participant.weight(topic, Collections.emptySet(), Collections.emptySet(), 3))
				.isCloseTo(WEIGHT1 + Participant.TOPIC_WEIGHT - .15, Offset.offset(1e-14));
	}

	@Test
	public void nonFriendGroupMemberDoNotAddWeight() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant nonFriend = new Participant("Non Friend", Participant.Language.BOTH);

		final double actual = participant.weight("", new HashSet<>(Arrays.asList(nonFriend)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1, Offset.offset(1e-14));
	}

	@Test
	public void aFriendAdds2ToTheWeight() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant friend = new Participant("Friend", Participant.Language.BOTH);
		participant.addFriends(Arrays.asList(friend));

		final double actual = participant.weight("", new HashSet<>(Arrays.asList(friend)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1 + Participant.FRIEND_WEIGHT, Offset.offset(1e-14));
	}

	@Test
	public void twofriendAdd4ToTheWeight() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant friend1 = new Participant("Friend1", Participant.Language.BOTH);
		final Participant friend2 = new Participant("Friend2", Participant.Language.BOTH);
		participant.addFriends(Arrays.asList(friend1, friend2));

		final double actual = participant.weight("", new HashSet<>(Arrays.asList(friend1, friend2)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1 + 2 * Participant.FRIEND_WEIGHT, Offset.offset(1e-14));
	}

	@Test
	public void friendsNotInGroupDoNotAddWeight() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant friend = new Participant("Friend", Participant.Language.BOTH);
		participant.addFriends(Arrays.asList(friend));

		final double actual = participant.weight("", new HashSet<>(Collections.emptyList()), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1, Offset.offset(1e-14));
	}

	@Test
	public void groupMembersNotBeingFriendsDoNotAddWeight() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant otherParicipant = new Participant("Friend", Participant.Language.BOTH);
		participant.addFriends(Arrays.asList());

		final double actual = participant.weight("", new HashSet<>(Arrays.asList(otherParicipant)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1, Offset.offset(1e-14));
	}

	@Test
	public void groupMemberHasParticipantAsFriendAddsTwoToWeight() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant groupMember = new Participant("Friend", Participant.Language.BOTH);
		groupMember.addFriends(Arrays.asList(participant));

		final double actual = participant.weight("", new HashSet<>(Arrays.asList(groupMember)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1 + Participant.FRIEND_WEIGHT, Offset.offset(1e-14));
	}

	@Test
	public void mutualFriendshipCountsTwice() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant groupMember = new Participant("Friend", Participant.Language.BOTH);
		groupMember.addFriends(Arrays.asList(participant));
		participant.addFriends(Arrays.asList(groupMember));

		final double actual = participant.weight("", new HashSet<>(Arrays.asList(groupMember)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1 + 2 * Participant.FRIEND_WEIGHT, Offset.offset(1e-14));
	}

	@Test
	public void unassignedFriendsLowerWeightABit() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant friend = new Participant("Friend", Participant.Language.BOTH);
		final Participant unpaired1 = new Participant("Unpaired1", Participant.Language.BOTH);
		final Participant unpaired2 = new Participant("Unpaired2", Participant.Language.BOTH);
		final Participant unpaired3 = new Participant("Unpaired3", Participant.Language.BOTH);
		final Participant unpaired4 = new Participant("Unpaired4", Participant.Language.BOTH);
		final Participant unpaired5 = new Participant("Unpaired5", Participant.Language.BOTH);

		participant.addFriends(Arrays.asList(friend));

		final HashSet<Participant> unpairedParticipants = new HashSet<>(
				Arrays.asList(friend, unpaired1, unpaired2, unpaired3, unpaired4, unpaired5));

		final double actual = participant.weight("", Collections.emptySet(), unpairedParticipants, 3);
		assertThat(actual).isCloseTo(WEIGHT1 - .2, Offset.offset(1e-14));
	}

	@Test
	public void enemiesDeduct10OfWeight() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant enemy = new Participant("Enemy", Participant.Language.BOTH);
		participant.addEnemies(Arrays.asList(enemy));

		final double actual = participant.weight("", new HashSet<>(Arrays.asList(enemy)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1 + Participant.ENEMY_WEIGHT, Offset.offset(1e-14));
	}

	@Test
	public void twoEnemiesDeduct20FromTheWeight() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant enemy1 = new Participant("Friend1", Participant.Language.BOTH);
		final Participant enemy2 = new Participant("Friend2", Participant.Language.BOTH);
		participant.addEnemies(Arrays.asList(enemy1, enemy2));

		final double actual = participant.weight("", new HashSet<>(Arrays.asList(enemy1, enemy2)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1 + 2 * Participant.ENEMY_WEIGHT, Offset.offset(1e-14));
	}

	@Test
	public void enemiesNotInGroupDoNotDeductWeight() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant enemy = new Participant("Friend", Participant.Language.BOTH);
		participant.addEnemies(Arrays.asList(enemy));

		final double actual = participant.weight("", new HashSet<>(Collections.emptyList()), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1, Offset.offset(1e-14));
	}

	@Test
	public void groupMembersNotBeingEnemiesDoNotDeductWeight() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant otherParicipant = new Participant("Friend", Participant.Language.BOTH);

		final double actual = participant.weight("", new HashSet<>(Arrays.asList(otherParicipant)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1, Offset.offset(1e-14));
	}

	@Test
	public void groupMemberHasParticipantAsEnemyDeductTenFromWeight() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant groupMember = new Participant("Friend", Participant.Language.BOTH);
		groupMember.addFriends(Arrays.asList(participant));

		final double actual = participant.weight("", new HashSet<>(Arrays.asList(groupMember)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1 + Participant.FRIEND_WEIGHT, Offset.offset(1e-14));
	}

	@Test
	public void mutualEnemiesCountTwice() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant groupMember = new Participant("Friend", Participant.Language.BOTH);
		groupMember.addFriends(Arrays.asList(participant));
		participant.addFriends(Arrays.asList(groupMember));

		final double actual = participant.weight("", new HashSet<>(Arrays.asList(groupMember)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1 + 2 * Participant.FRIEND_WEIGHT, Offset.offset(1e-14));
	}

	@Test
	public void unassignedEnemyIncreasesWeightABit() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("unrelated Topic"));
		final Participant friend = new Participant("Enemy", Participant.Language.BOTH);
		final Participant unpaired1 = new Participant("Unpaired1", Participant.Language.BOTH);
		final Participant unpaired2 = new Participant("Unpaired2", Participant.Language.BOTH);
		final Participant unpaired3 = new Participant("Unpaired3", Participant.Language.BOTH);
		final Participant unpaired4 = new Participant("Unpaired4", Participant.Language.BOTH);
		final Participant unpaired5 = new Participant("Unpaired5", Participant.Language.BOTH);

		participant.addEnemies(Arrays.asList(friend));

		final HashSet<Participant> unpairedParticipants = new HashSet<>(
				Arrays.asList(friend, unpaired1, unpaired2, unpaired3, unpaired4, unpaired5));

		final double actual = participant.weight("", Collections.emptySet(), unpairedParticipants, 3);
		assertThat(actual).isCloseTo(WEIGHT1 + 1, Offset.offset(1e-14));
	}

	@Test
	public void englishPreferenceVsBothLanguagesDecreasesWeightSlightly() {
		final Participant participantBoth = new Participant("Aa", Participant.Language.BOTH);
		final Participant participantEnglish = new Participant("Aa", Participant.Language.ENGLISH);
		double expectedDifference = Participant.TOPIC_WEIGHT + Participant.LANGUAGE_MISMATCH_WEIGHT/15;
		double actual = participantBoth.weight("unrelated Topic", new HashSet<>(Arrays.asList(participantEnglish)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1 + expectedDifference, Offset.offset(1e-14));
		actual = participantEnglish.weight("unrelated Topic", new HashSet<>(Arrays.asList(participantBoth)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT2 + expectedDifference, Offset.offset(1e-14));
	}
	
	@Test
	public void germanPreferenceVsBothLanguagesDecreasesWeightSlightly() {
		final Participant participantBoth = new Participant("Aa", Participant.Language.BOTH);
		final Participant participantGerman = new Participant("Aa", Participant.Language.GERMAN);
		double expectedDifference = Participant.TOPIC_WEIGHT + Participant.LANGUAGE_MISMATCH_WEIGHT/15;
		double actual = participantBoth.weight("unrelated Topic", new HashSet<>(Arrays.asList(participantGerman)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1 + expectedDifference, Offset.offset(1e-14));
		actual = participantGerman.weight("unrelated Topic", new HashSet<>(Arrays.asList(participantBoth)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT2 + expectedDifference, Offset.offset(1e-14));
	}

	@Test
	public void germanPreferenceVsEnglishDecreasesWeight() {
		final Participant participantEnglish = new Participant("Aa", Participant.Language.ENGLISH);
		final Participant participantGerman = new Participant("Aa", Participant.Language.GERMAN);
		double expectedDifference = Participant.TOPIC_WEIGHT + Participant.LANGUAGE_MISMATCH_WEIGHT;
		double actual = participantEnglish.weight("unrelated Topic", new HashSet<>(Arrays.asList(participantGerman)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT1 + expectedDifference, Offset.offset(1e-14));
		actual = participantGerman.weight("unrelated Topic", new HashSet<>(Arrays.asList(participantEnglish)), Collections.emptySet(), 3);
		assertThat(actual).isCloseTo(WEIGHT2 + expectedDifference, Offset.offset(1e-14));
	}

	
	@Test
	public void removeTopicDoesNothingIfTopicDoesNotMatch() {
		final String name = "Aa";
		final String topic = "Topic";
		final Participant participant = new Participant(name, Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList(topic, "Unrelated Topic"));
		final Group group = new Group(Arrays.asList(participant), "Other topic");
		participant.accountForGroupParticipation(group);
		assertThat(participant.weight(topic, Collections.emptySet(), Collections.emptySet(), 2))
				.isCloseTo(WEIGHT2 + Participant.TOPIC_WEIGHT - .1, Offset.offset(1e-14));
	}

	@Test
	public void removeUsedTopic() {
		final String name = "Aa";
		final String topic = "Topic";
		final Participant participant = new Participant(name, Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList(topic, "Unrelated Topic"));
		final Group group = new Group(Arrays.asList(participant), topic);
		participant.accountForGroupParticipation(group);
		assertThat(participant.weight(topic, Collections.emptySet(), Collections.emptySet(), 2)).isCloseTo(WEIGHT2, Offset.offset(1e-14));
	}

	@Test
	public void aSecondPairingWithTheSamePersonRemoves5OfWeight() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		final Participant otherParticipant = new Participant("Bb", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("Topic"));
		final Group group = new Group(Arrays.asList(participant, otherParticipant), "Unrelated Topic");
		participant.accountForGroupParticipation(group);
		assertThat(participant.weight("Another Topic", new HashSet<>(Arrays.asList(otherParticipant)), Collections.emptySet(), 2))
				.isCloseTo(WEIGHT3 + Participant.ALREADY_PAIRED_WEIGHT, Offset.offset(1e-14));
	}

	@Test
	public void resetRandomNumber() {
		final Participant participant = new Participant("Aa", Participant.Language.BOTH);
		participant.addPreferredTopics(Arrays.asList("Topic"));
		participant.resetRandomNumber();
		assertThat(participant.weight("Another Topic", Collections.emptySet(), Collections.emptySet(), 2)).isCloseTo(WEIGHT2,
				Offset.offset(1e-14));
	}
}
