package net.xmp.mk.groupselection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;

public class FormParserGoogle {

	private final Collection<String> allParticipantNames;
	private final Collection<String> preferences;

	private static final String SUB_FIELD_SEPARATOR = ", ";

	public FormParserGoogle(final Collection<String> allParticipantNames, final List<String> preferences) {
		this.allParticipantNames = allParticipantNames;
		this.preferences = preferences;
	}

	public List<Participant> parse() {
		final Map<String, Participant> participants = allParticipantNames.stream().map(n -> new Participant(n, Participant.Language.BOTH))
				.collect(Collectors.toMap(p -> p.name(), Function.identity()));
		final Set<String> allNamesHavingPreferences = new HashSet<>();
		for (final String preferenceLine : preferences) {
			final String[] fields = StringUtils.splitPreserveAllTokens(preferenceLine, '\t');
			final String name = fields[1];
			if (!allNamesHavingPreferences.add(name)) {
				participants.put(name, new Participant(name, Participant.Language.BOTH));
				System.out.println("!!Attention, all preferences were deleted, since it has a duplicate entry: " + name);
				continue;
			}
			final Participant participant = participants.computeIfAbsent(name, n -> new Participant(n, Participant.Language.BOTH));
			final String friendField = fields[2];
			if (friendField.length() > 0) {
				final Collection<Participant> friends = Arrays.stream(StringUtils.splitByWholeSeparator(friendField, SUB_FIELD_SEPARATOR))
						.map(e -> participants.computeIfAbsent(e, n -> new Participant(n, Participant.Language.BOTH))).collect(Collectors.toList());
				participant.addFriends(friends);
			}
			final String enemiesField = fields[3];
			if (enemiesField.length() > 0) {
				List<Participant> enemies = Arrays.stream(StringUtils.splitByWholeSeparator(enemiesField, SUB_FIELD_SEPARATOR))
						.map(e -> participants.computeIfAbsent(e, n -> new Participant(n, Participant.Language.BOTH))).collect(Collectors.toList());
				if (enemies.size() > 3) {
					Collections.shuffle(enemies);
					enemies = enemies.subList(0, 3);
				}
				participant.addEnemies(enemies);
			}
			final String topicField = fields[4];
			if (topicField.length() > 0) {
				final Collection<String> topics = Arrays.asList(StringUtils.splitByWholeSeparator(topicField, SUB_FIELD_SEPARATOR));
				participant.addPreferredTopics(topics);
			}
		}
		return new ArrayList<>(participants.values());
	}

}
