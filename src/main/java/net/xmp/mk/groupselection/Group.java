package net.xmp.mk.groupselection;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.commons.collections4.set.UnmodifiableSet;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

public class Group {

	private final Set<Participant> participants;
	final String topic;

	public Group(final Collection<Participant> participants, final String topic) {
		this.topic = topic;
		this.participants = UnmodifiableSet.unmodifiableSet(new HashSet<>(participants));
	}

	public Set<Participant> participants() {
		return participants;
	}

	public String topic() {
		return topic;
	}

	public int mutualEnemiesCount() {
		return participants.stream().mapToInt(p -> p.enemyCountInGroup(this)).reduce(0, Integer::sum);
	}

	public void print(final char groupId) {
		final String participantsString = participants.stream().map(p -> p.name()).sorted()
				.collect(Collectors.joining(", "));
		final String topicString = topic == null ? "<No topic suggestion>" : topic;
		System.out.println("Group " + groupId + ": " + topicString + "\n\t" + participantsString);
	}

	@Override
	public boolean equals(final Object that) {
		return EqualsBuilder.reflectionEquals(this, that);
	}

	@Override
	public int hashCode() {
		return HashCodeBuilder.reflectionHashCode(this);
	}

	@Override
	public String toString() {
		return topic + ": " + participants.toString();
	}
}
