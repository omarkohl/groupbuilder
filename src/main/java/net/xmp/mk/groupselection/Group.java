package net.xmp.mk.groupselection;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.commons.collections4.set.UnmodifiableSet;
import org.apache.commons.lang3.builder.EqualsBuilder;

public class Group {

	private final Set<Participant> participants;
	private final String topic;

	public Group(Collection<Participant> participants, String topic) {
		this.topic = topic;
		this.participants = UnmodifiableSet.unmodifiableSet(new HashSet<>(participants));
	}

	public Set<Participant> participants() {
		return participants;
	}

	public void print(char groupId) {
		final String participantsString = participants.stream().map(p -> p.name()).collect(Collectors.joining(", "));
		System.out.println("Group: " + groupId + ": " + participantsString);
	}

	@Override
	public boolean equals(Object that) {
		return EqualsBuilder.reflectionEquals(this, that);
	}

	@Override
	public String toString() {
		return topic + ": " + participants.toString();
	}
}
