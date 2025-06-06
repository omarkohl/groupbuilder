package net.xmp.mk.groupselection;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class Selector {

	private static final class TopicCount implements Comparable<TopicCount> {
		private final String topic;
		private final int count;

		private TopicCount(final String topic, final int count) {
			this.topic = topic;
			this.count = count;
		}

		@Override
		public int compareTo(final TopicCount that) {
			return Integer.compare(count, that.count);
		}
	}

	private final List<Participant> allParticipants = new ArrayList<>();
	private final int maximalGroupSize;

	public Selector(final int maximalGroupSize) {
		this.maximalGroupSize = maximalGroupSize;

	}

	public void addParticipant(final Participant newParticipant) {
		allParticipants.add(newParticipant);
	}

	public void addParticipants(final Collection<Participant> newParticipants) {
		allParticipants.addAll(newParticipants);
	}

	public void resetAllRandomNumbers() {
		for (final Participant participant : allParticipants) {
			participant.resetRandomNumber();
		}
	}

	public List<Group> makeGroups() {
		final List<Group> result = new ArrayList<>();
		final LinkedList<Participant> unusedParticipants = new LinkedList<>(allParticipants);
		while (unusedParticipants.size() > 0) {
			final int unusedParticipantCount = unusedParticipants.size();
			final int nextGroupSize = (int) Math.round(unusedParticipantCount / Math.ceil((double) unusedParticipantCount / maximalGroupSize));
			final String nextTopic = findNextTopic(unusedParticipants, nextGroupSize);

			final Set<Participant> nextGroup = new HashSet<>();
			for (int i = 0; i < nextGroupSize; i++) {
				final Set<Participant> unusedParticipantsSet = new HashSet<>(unusedParticipants);
				unusedParticipants
						.sort((lhs, rhs) -> Double.compare(rhs.weight(nextTopic, nextGroup, unusedParticipantsSet, maximalGroupSize),
								lhs.weight(nextTopic, nextGroup, unusedParticipantsSet, maximalGroupSize)));
				nextGroup.add(unusedParticipants.poll());
			}
			result.add(new Group(nextGroup, nextTopic));
		}
		return result;
	}

	private String findNextTopic(final LinkedList<Participant> unusedParticipants, final int nextGroupSize) {
		final List<TopicCount> sortedTopics = sortedTopicCount(unusedParticipants);
		String nextTopicCandidate = null;
		for (final TopicCount topic : sortedTopics) {
			nextTopicCandidate = topic.topic;
			if (topic.count >= nextGroupSize) {
				break;
			}
		}
		return nextTopicCandidate;
	}

	private List<TopicCount> sortedTopicCount(final Collection<Participant> unusedParticipants) {
		final Map<String, Integer> counts = new HashMap<>();

		for (final Participant participant : unusedParticipants) {
			for (final String topic : participant.preferredTopics()) {
				counts.merge(topic, 1, (t, count) -> count + 1);
			}
		}
		final List<TopicCount> result = counts.entrySet().stream().map(entry -> new TopicCount(entry.getKey(), entry.getValue()))
				.collect(Collectors.toList());
		Collections.sort(result);
		return result;
	}

}
