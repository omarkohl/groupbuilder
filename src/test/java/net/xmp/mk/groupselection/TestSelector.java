package net.xmp.mk.groupselection;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;

import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;

public class TestSelector {

	private final Selector selector = new Selector(3);

	private Participant participantA;
	private Participant participantB;
	private Participant participantC;
	private Participant participantD;
	private Participant participantE;
	private Participant participantF;
	private Participant participantG;
	private Participant participantH;

	@Before
	public void before() {
		RandomDoublesSingleton.returnElementsFromList(Arrays.asList(.0, .1, .2, .3, .4, .5, .6, .7, .8, .85, .9, .91, .92));
		participantA = new Participant("participantA", Participant.Language.BOTH);
		participantB = new Participant("participantB", Participant.Language.BOTH);
		participantC = new Participant("participantC", Participant.Language.BOTH);
		participantD = new Participant("participantD", Participant.Language.BOTH);
		participantE = new Participant("participantE", Participant.Language.BOTH);
		participantF = new Participant("participantF", Participant.Language.BOTH);
		participantG = new Participant("participantG", Participant.Language.BOTH);
		participantH = new Participant("participantH", Participant.Language.BOTH);
		participantA.addPreferredTopics(Arrays.asList("Topic 1"));
		participantB.addPreferredTopics(Arrays.asList("Topic 1", "Topic 2"));
		participantC.addPreferredTopics(Arrays.asList("Topic 2"));
		participantD.addPreferredTopics(Arrays.asList("Topic 2", "Topic 3"));
		participantF.addPreferredTopics(Arrays.asList("Topic 3"));
		participantG.addPreferredTopics(Arrays.asList("Topic 3"));
		participantH.addPreferredTopics(Arrays.asList("Topic 3"));
	}

	@AfterClass
	public static void afterClass() {
		RandomDoublesSingleton.returnRandomNumbers();
	}

	@Test
	public void returnsEmptyGroupingWithoutParticipants() {
		final List<Group> actual = selector.makeGroups();
		assertThat(actual).isEmpty();
	}

	@Test
	public void twoParticipantsAreInOneGroup() {
		selector.addParticipant(participantA);
		selector.addParticipant(participantB);
		final List<Group> actual = selector.makeGroups();

		final Group expected = new Group(Arrays.asList(participantA, participantB), "Topic 1");
		assertThat(actual).contains(expected);

	}

	@Test
	public void maximalGroupsizeIsAdhered() {
		selector.addParticipant(participantA);
		selector.addParticipant(participantB);
		selector.addParticipant(participantC);
		selector.addParticipant(participantD);
		final List<Group> actual = selector.makeGroups();

		final Group expected1 = new Group(Arrays.asList(participantA, participantB), "Topic 1");
		final Group expected2 = new Group(Arrays.asList(participantC, participantD), "Topic 2");
		assertThat(actual).contains(expected1, expected2);
	}

	@Test
	public void topicsAreAssignedMeaningful() {
		selector.addParticipant(participantA);
		selector.addParticipant(participantB);
		selector.addParticipant(participantC);
		selector.addParticipant(participantD);
		selector.addParticipant(participantE);
		selector.addParticipant(participantF);
		selector.addParticipant(participantG);
		selector.addParticipant(participantH);

		final List<Group> actual = selector.makeGroups();

		final Group expected1 = new Group(Arrays.asList(participantE, participantC, participantD), "Topic 2");
		final Group expected2 = new Group(Arrays.asList(participantF, participantG, participantH), "Topic 3");
		final Group expected3 = new Group(Arrays.asList(participantA, participantB), "Topic 1");
		assertThat(actual).contains(expected1, expected2, expected3);
	}

	@Test
	public void noTopicIsChosenWhenThereAreNoParticipantsWithTopicLeft() {
		final Participant noTopicParticipant1 = new Participant("NoTopic1", Participant.Language.BOTH);
		final Participant noTopicParticipant2 = new Participant("NoTopic2", Participant.Language.BOTH);
		final Participant noTopicParticipant3 = new Participant("NoTopic3", Participant.Language.BOTH);
		final String topic = "Topic 1";
		final Participant topicParticipant = new Participant("Topic", Participant.Language.BOTH);
		topicParticipant.addPreferredTopics(Arrays.asList(topic));
		selector.addParticipant(topicParticipant);
		selector.addParticipant(noTopicParticipant1);
		selector.addParticipant(noTopicParticipant2);
		selector.addParticipant(noTopicParticipant3);
		final List<Group> actual = selector.makeGroups();

		final Group expected1 = new Group(Arrays.asList(topicParticipant, noTopicParticipant3), "Topic 1");
		final Group expected2 = new Group(Arrays.asList(noTopicParticipant1, noTopicParticipant2), null);
		assertThat(actual).contains(expected1, expected2);
	}

	@Test
	public void enemyOverridesTopic() {
		participantA.addEnemies(Arrays.asList(participantB));

		selector.addParticipant(participantA);
		selector.addParticipant(participantB);
		selector.addParticipant(participantC);
		selector.addParticipant(participantD);

		final List<Group> actual = selector.makeGroups();

		final Group expected1 = new Group(Arrays.asList(participantB, participantD), "Topic 2");
		final Group expected2 = new Group(Arrays.asList(participantA, participantC), "Topic 1");
		assertThat(actual).contains(expected1, expected2);
	}

	@Test
	public void friendshipOverridesLuck() {
		participantD.addFriends(Arrays.asList(participantH));

		selector.addParticipant(participantD);
		selector.addParticipant(participantF);
		selector.addParticipant(participantG);
		selector.addParticipant(participantH);

		final List<Group> actual = selector.makeGroups();

		final Group expected1 = new Group(Arrays.asList(participantD, participantH), "Topic 3");
		final Group expected2 = new Group(Arrays.asList(participantF, participantG), "Topic 3");
		assertThat(actual).contains(expected1, expected2);
	}

}
