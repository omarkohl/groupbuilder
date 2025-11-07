package net.xmp.mk.groupselection;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import org.junit.Test;

public class TestFormParser {

	@Test
	public void onlyParticipantsWithoutPreferences() {
		final String nameA = "Aa";
		final String nameB = "Bb";
		final String nameC = "Cc";
		final FormParserGoogle formParser = new FormParserGoogle(Arrays.asList(nameA, nameB, nameC),
				Collections.emptyList());

		final Collection<Participant> actual = formParser.parse();

		final Participant participantA = new Participant(nameA, Participant.Language.BOTH);
		final Participant participantB = new Participant(nameA, Participant.Language.BOTH);
		final Participant participantC = new Participant(nameA, Participant.Language.BOTH);

		assertThat(actual).contains(participantA, participantB, participantC);
	}

	@Test
	public void parseFriend() {
		final String participantName = "Participant";
		final String friendName = "Friend";

		final String participantLine = "2025\t" + participantName + "\t" + friendName + "\t\t";
		final FormParserGoogle formParser = new FormParserGoogle(Arrays.asList(friendName),
				Arrays.asList(participantLine));

		final List<Participant> actual = formParser.parse();

		final Participant participant = findParticipantByName(actual, participantName);
		final Participant friend = findParticipantByName(actual, friendName);

		assertThat(participant.name()).isEqualTo(participantName);
		assertThat(friend.name()).isEqualTo(friendName);

		final double actualWeight = participant.weight(null, new HashSet<>(Arrays.asList(friend)),
				Collections.emptySet(), 2);
		assertThat(actualWeight).isGreaterThan(6);
	}

	@Test
	public void parseMultipleFriends() {
		final String participantName = "Participant";
		final String friendName = "Enemy";
		final String friend2Name = "Enemy2";

		final String participantLine = "2025\t" + participantName + "\t" + friendName + ", " + friend2Name + "\t\t";
		final FormParserGoogle formParser = new FormParserGoogle(Arrays.asList(friendName),
				Arrays.asList(participantLine));

		final List<Participant> actual = formParser.parse();

		final Participant participant = findParticipantByName(actual, participantName);
		final Participant friend = findParticipantByName(actual, friendName);
		final Participant friend2 = findParticipantByName(actual, friend2Name);

		assertThat(participant.name()).isEqualTo(participantName);
		assertThat(friend.name()).isEqualTo(friendName);
		assertThat(friend2.name()).isEqualTo(friend2Name);

		final double actualFriendWeight = participant.weight(null, new HashSet<>(Arrays.asList(friend)),
				Collections.emptySet(), 2);
		assertThat(actualFriendWeight).isGreaterThanOrEqualTo(6);
		final double actualFriend2Weight = participant.weight(null, new HashSet<>(Arrays.asList(friend2)),
				Collections.emptySet(), 2);
		assertThat(actualFriend2Weight).isGreaterThanOrEqualTo(6);
	}

	@Test
	public void parseEnemy() {
		final String participantName = "Participant";
		final String enemyName = "Enemy";

		final String participantLine = "2025\t" + participantName + "\t\t" + enemyName + "\t";
		final FormParserGoogle formParser = new FormParserGoogle(Arrays.asList(enemyName),
				Arrays.asList(participantLine));

		final List<Participant> actual = formParser.parse();

		final Participant participant = actual.get(0);
		final Participant enemy = actual.get(1);

		assertThat(participant.name()).isEqualTo(participantName);
		assertThat(enemy.name()).isEqualTo(enemyName);

		final double actualWeight = participant.weight(null, new HashSet<>(Arrays.asList(enemy)),
				Collections.emptySet(), 2);
		assertThat(actualWeight).isLessThanOrEqualTo(-1);
	}

	@Test
	public void parseMultipleEnemies() {
		final String participantName = "Participant";
		final String enemyName = "Enemy";
		final String enemy2Name = "Enemy2";

		final String participantLine = "2025\t" + participantName + "\t\t" + enemyName + ", " + enemy2Name + "\t";
		final FormParserGoogle formParser = new FormParserGoogle(Arrays.asList(enemyName),
				Arrays.asList(participantLine));

		final List<Participant> actual = formParser.parse();

		final Participant participant = findParticipantByName(actual, participantName);
		final Participant enemy = findParticipantByName(actual, enemyName);
		final Participant enemy2 = findParticipantByName(actual, enemy2Name);

		assertThat(participant.name()).isEqualTo(participantName);
		assertThat(enemy.name()).isEqualTo(enemyName);
		assertThat(enemy2.name()).isEqualTo(enemy2Name);

		final double actualEnemyWeight = participant.weight(null, new HashSet<>(Arrays.asList(enemy)),
				Collections.emptySet(), 2);
		assertThat(actualEnemyWeight).isLessThanOrEqualTo(-1);
		final double actualEnemy2Weight = participant.weight(null, new HashSet<>(Arrays.asList(enemy2)),
				Collections.emptySet(), 2);
		assertThat(actualEnemy2Weight).isLessThanOrEqualTo(-1);
	}

	@Test
	public void discardEnemiesAbove3Randomly() {
		final String participantName = "Participant";
		final String enemyName = "Enemy";
		final String enemy2Name = "Enemy2";
		final String enemy3Name = "Enemy3";
		final String enemy4Name = "Enemy4";

		final String participantLine = "2025\t" + participantName + "\t\t" + enemyName + ", " + enemy2Name + ", "
				+ enemy3Name + ", " + enemy4Name + "\tSome Topic";
		final FormParserGoogle formParser = new FormParserGoogle(Arrays.asList(enemyName),
				Arrays.asList(participantLine));

		final List<Participant> actual = formParser.parse();

		final Participant participant = findParticipantByName(actual, participantName);
		final Participant enemy = findParticipantByName(actual, enemyName);
		final Participant enemy2 = findParticipantByName(actual, enemy2Name);
		final Participant enemy3 = findParticipantByName(actual, enemy3Name);
		final Participant enemy4 = findParticipantByName(actual, enemy4Name);

		final double actualEnemyWeight = participant.weight(null, new HashSet<>(Arrays.asList(enemy)),
				Collections.emptySet(), 2);
		final double actualEnemy2Weight = participant.weight(null, new HashSet<>(Arrays.asList(enemy2)),
				Collections.emptySet(), 2);
		final double actualEnemy3Weight = participant.weight(null, new HashSet<>(Arrays.asList(enemy3)),
				Collections.emptySet(), 2);
		final double actualEnemy4Weight = participant.weight(null, new HashSet<>(Arrays.asList(enemy4)),
				Collections.emptySet(), 2);
		assertThat(actualEnemyWeight + actualEnemy2Weight + actualEnemy3Weight + actualEnemy4Weight)
				.isGreaterThan(3 * Participant.ENEMY_WEIGHT);
	}

	@Test
	public void parseMultipleTopics() {
		final String participantName = "Participant";
		final String topic1 = "Topic 1";
		final String topic2 = "Enemy2";

		final String participantLine = "2025\t" + participantName + "\t\t\t" + topic1 + ", " + topic2;
		final FormParserGoogle formParser = new FormParserGoogle(Collections.emptyList(),
				Arrays.asList(participantLine));

		final List<Participant> actual = formParser.parse();

		final Participant participant = actual.get(0);

		assertThat(participant.name()).isEqualTo(participantName);

		final double nonMatchingTopicWeight = participant.weight("Non mathing topic", Collections.emptySet(),
				Collections.emptySet(), 2);
		assertThat(nonMatchingTopicWeight).isLessThanOrEqualTo(1);
		final double topic1Weight = participant.weight(topic1, Collections.emptySet(), Collections.emptySet(), 2);
		assertThat(topic1Weight).isGreaterThanOrEqualTo(2);
		final double topic2Weight = participant.weight(topic2, Collections.emptySet(), Collections.emptySet(), 2);
		assertThat(topic2Weight).isGreaterThanOrEqualTo(2);
	}

	@Test
	public void doNotParseAnyPreferencesOnDuplicatePreferenceEntry() {
		final String name = "SomeName";
		final String topic = "SomeTopic";
		final String participantLine = "2025\t" + name + "\t\t\t" + topic;
		final FormParserGoogle formParser = new FormParserGoogle(Collections.emptyList(),
				Arrays.asList(participantLine, participantLine));
		final List<Participant> actual = formParser.parse();

		final Participant participant = actual.get(0);
		// No topic parsed, thus we have the topic bonus on every topic.
		assertThat(participant.weight("other Topic", Collections.emptySet(), Collections.emptySet(), 2))
				.isGreaterThan(1);
	}

	private Participant findParticipantByName(final Collection<Participant> participants, final String name) {
		return participants.stream().filter(p -> name.equals(p.name())).findFirst().get();
	}

}
