package net.xmp.mk.groupselection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;

public class FormParser {

	private final Collection<String> allParticipantNames;
	private final Collection<String> preferences;

	private static final char SUB_FIELD_SEPERATOR = ',';

	public FormParser(final Collection<String> allParticipantNames, final List<String> preferences) {
		this.allParticipantNames = allParticipantNames;
		this.preferences = preferences.stream().map(s -> StringUtils.replace(s, ", ", ",")).collect(Collectors.toList());
	}

	public List<Participant> parse() {
		final Map<String, Participant> participants = allParticipantNames.stream().map(n -> new Participant(n))
				.collect(Collectors.toMap(p -> p.name(), Function.identity()));
		for (final String preferenceLine : preferences) {
			final String[] fields = StringUtils.splitPreserveAllTokens(preferenceLine, '\t');
			final String name = fields[1];
			final Participant participant = participants.computeIfAbsent(name, n -> new Participant(n));
			final String friendField = fields[2];
			if (friendField.length() > 0) {
				final Collection<Participant> friends = Arrays.stream(StringUtils.split(friendField, SUB_FIELD_SEPERATOR))
						.map(e -> participants.computeIfAbsent(e, n -> new Participant(n))).collect(Collectors.toList());
				participant.addFriends(friends);
			}
			final String enemiesField = fields[3];
			if (enemiesField.length() > 0) {
				final Collection<Participant> enemies = Arrays.stream(StringUtils.split(enemiesField, SUB_FIELD_SEPERATOR))
						.map(e -> participants.computeIfAbsent(e, n -> new Participant(n))).collect(Collectors.toList());
				participant.addEnemies(enemies);
			}
			final String topicField = fields[4];
			if (topicField.length() > 0) {
				final Collection<String> topics = Arrays.asList(StringUtils.split(topicField, SUB_FIELD_SEPERATOR));
				participant.addPreferredTopics(topics);
			}
		}
		return new ArrayList<>(participants.values());
	}

}
