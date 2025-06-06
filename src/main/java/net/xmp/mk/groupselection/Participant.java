package net.xmp.mk.groupselection;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

import org.apache.commons.collections4.set.UnmodifiableSet;

public class Participant {

	static final double TOPIC_WEIGHT = 5;
	static final double FRIEND_WEIGHT = 2;
	static final double ENEMY_WEIGHT = -10;
	static final double ALREADY_PAIRED_WEIGHT = -2;

	private final String name;
	private final Set<String> preferredTopics = new HashSet<>();
	private final Set<Participant> friends = new HashSet<>();
	private final Set<Participant> enemies = new HashSet<>();
	private final Set<Participant> alreadyPaired = new HashSet<>();
	double randomWeight;

	public Participant(final String name) {
		this.name = name;
		randomWeight = RandomDoublesSingleton.instance().next();
	}

	public void addFriends(final Collection<Participant> newFriends) {
		friends.addAll(newFriends);
	}

	public void addEnemies(final Collection<Participant> newEnemies) {
		enemies.addAll(newEnemies);
	}

	public void addPreferredTopics(final Collection<String> newPreferredTopics) {
		preferredTopics.addAll(newPreferredTopics);
	}

	public String name() {
		return name;
	}

	public Set<String> preferredTopics() {
		return UnmodifiableSet.unmodifiableSet(preferredTopics);
	}

	public double weight(final String topic, final Set<Participant> particpantsAlreadyInGroup, final Set<Participant> unpairedParticipants,
			final int groupSize) {
		double topicWeight = preferredTopics.isEmpty() || preferredTopics.contains(topic) ? TOPIC_WEIGHT : 0;
		if (preferredTopics.size() > 1) {
			topicWeight -= .2 * (1 - 1. / preferredTopics.size());
		}
		final double friendsWeight = relationshipWeight(p -> p.friends, particpantsAlreadyInGroup, FRIEND_WEIGHT);
		final double enemiesWeight = relationshipWeight(p -> p.enemies, particpantsAlreadyInGroup, ENEMY_WEIGHT);
		final double alreadyPairedWeight = relationshipWeight(p -> p.alreadyPaired, particpantsAlreadyInGroup, ALREADY_PAIRED_WEIGHT);
		final double unpairedFriendsWeight = unpairedRelationshipWeight(p -> p.friends, unpairedParticipants, FRIEND_WEIGHT, groupSize);
		final double unpairedEnemiesWeight = unpairedRelationshipWeight(p -> p.enemies, unpairedParticipants, ENEMY_WEIGHT, groupSize);
		return topicWeight + friendsWeight + enemiesWeight + alreadyPairedWeight + unpairedFriendsWeight + unpairedEnemiesWeight + randomWeight;
	}

	private double relationshipWeight(final Function<Participant, Set<Participant>> relationshipFunction,
			final Set<Participant> particpantsAlreadyInGroup, final double singleWeight) {
		final HashSet<Participant> relationshipAlreadyInGroup = new HashSet<>(relationshipFunction.apply(this));
		relationshipAlreadyInGroup.retainAll(particpantsAlreadyInGroup);
		final long participantsHavingMeAsRelation = particpantsAlreadyInGroup.stream().filter(p -> relationshipFunction.apply(p).contains(this))
				.count();
		return (relationshipAlreadyInGroup.size() + participantsHavingMeAsRelation) * singleWeight;
	}

	private double unpairedRelationshipWeight(final Function<Participant, Set<Participant>> relationshipFunction,
			final Set<Participant> particpantsUnpaired, final double relationshipWeight, final int groupSize) {
		final int participantsUnpairedSize = particpantsUnpaired.size();
		if (participantsUnpairedSize == 0) {
			return 0;
		}
		double result = relationshipWeight(relationshipFunction, particpantsUnpaired, relationshipWeight);
		result *= -.2 * groupSize / particpantsUnpaired.size();
		return result;
	}

	public void accountForGroupParticipation(final Group lastGroupOfParticipant) {
		resetRandomNumber();
		preferredTopics.remove(lastGroupOfParticipant.topic);
		final Set<Participant> lastParticipants = groupMembersExcludingMyself(lastGroupOfParticipant);
		alreadyPaired.addAll(lastParticipants);
	}

	private Set<Participant> groupMembersExcludingMyself(final Group lastGroupOfParticipant) {
		final Set<Participant> lastParticipants = new HashSet<Participant>(lastGroupOfParticipant.participants());
		lastParticipants.remove(this);
		return lastParticipants;
	}

	public int enemyCountInGroup(final Group group) {
		final Set<Participant> groupMembersExcludingMyself = groupMembersExcludingMyself(group);
		groupMembersExcludingMyself.retainAll(enemies);
		return groupMembersExcludingMyself.size();
	}

	public void resetRandomNumber() {
		randomWeight = RandomDoublesSingleton.instance().next();
	}

	@Override
	public String toString() {
		return name;
	}

	@Override
	public boolean equals(final Object obj) {
		if (!(obj instanceof Participant)) {
			return false;
		}
		final Participant that = (Participant) obj;
		return name.equals(that.name);
	}

	@Override
	public int hashCode() {
		return name.hashCode();
	}

}
