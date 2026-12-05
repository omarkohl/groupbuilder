package net.xmp.mk.groupselection;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import org.apache.commons.collections4.set.UnmodifiableSet;

public class Participant {

	public static enum Language {
		GERMAN, ENGLISH, BOTH
	}

	static final double TOPIC_WEIGHT = 5;
	static final double FRIEND_WEIGHT = 2;
	static final double ENEMY_WEIGHT = -10;
	static final double LANGUAGE_MISMATCH_WEIGHT = -8;
	static final double ALREADY_PAIRED_WEIGHT = -2;

	private final String name;
	private Language language;
	private final Set<String> preferredTopics = new HashSet<>();
	private final Set<Participant> friends = new HashSet<>();
	private final Set<Participant> enemies = new HashSet<>();
	private final Set<Participant> alreadyPaired = new HashSet<>();
	private double randomWeight;

	public Participant(final String name) {
		this.name = name;
		randomWeight = RandomDoublesSingleton.instance().next();
		language = Language.BOTH;
	}

	public void setLanguage(Language language) {
		this.language = language;
	}

	public void addFriends(final Collection<Participant> newFriends) {
		friends.addAll(newFriends);
	}

	public void addEnemies(final Collection<Participant> newEnemies) {
		addEnemies(newEnemies, 3);
	}

	/** Adds enemies. If there are more than {@code max} in total, a random selection is kept. */
	public void addEnemies(final Collection<Participant> newEnemies, final int max) {
		if (enemies.size() + newEnemies.size() > max) {
			List<Participant> enemiesToAdd = new ArrayList<>(newEnemies);
			Collections.shuffle(enemiesToAdd);
			enemiesToAdd = enemiesToAdd.subList(0, Math.max(0, max - enemies.size()));
			enemies.addAll(enemiesToAdd);
		} else {
			enemies.addAll(newEnemies);
		}
	}

	public void addPreferredTopics(final Collection<String> newPreferredTopics) {
		if (newPreferredTopics != null)
			preferredTopics.addAll(newPreferredTopics);
	}

	public String name() {
		return name;
	}

	public Set<String> preferredTopics() {
		return UnmodifiableSet.unmodifiableSet(preferredTopics);
	}

	public double weight(final String topic, final Set<Participant> particpantsAlreadyInGroup,
			final Set<Participant> unpairedParticipants, final int groupSize) {
		double topicWeight = preferredTopics.isEmpty() || preferredTopics.contains(topic) ? TOPIC_WEIGHT : 0;
		if (preferredTopics.size() > 1) {
			topicWeight -= .2 * (1 - 1. / preferredTopics.size());
		}
		final double friendsWeight = relationshipWeight(p -> p.friends, particpantsAlreadyInGroup, FRIEND_WEIGHT);
		final double enemiesWeight = relationshipWeight(p -> p.enemies, particpantsAlreadyInGroup, ENEMY_WEIGHT);
		final double alreadyPairedWeight = relationshipWeight(p -> p.alreadyPaired, particpantsAlreadyInGroup,
				ALREADY_PAIRED_WEIGHT);
		final double unpairedFriendsWeight = unpairedRelationshipWeight(p -> p.friends, unpairedParticipants,
				FRIEND_WEIGHT, groupSize);
		final double unpairedEnemiesWeight = unpairedRelationshipWeight(p -> p.enemies, unpairedParticipants,
				ENEMY_WEIGHT, groupSize);
		final double languageWeight = languageWeight(particpantsAlreadyInGroup);
		return topicWeight + friendsWeight + enemiesWeight + alreadyPairedWeight + unpairedFriendsWeight
				+ unpairedEnemiesWeight + languageWeight + randomWeight;
	}

	private double languageWeight(Set<Participant> particpantsAlreadyInGroup) {
		boolean englishInGroup = particpantsAlreadyInGroup.stream().anyMatch(p -> p.language == Language.ENGLISH);
		boolean germanInGroup = particpantsAlreadyInGroup.stream().anyMatch(p -> p.language == Language.GERMAN);
		if (language == Language.BOTH) {
			if (englishInGroup || germanInGroup)
				return LANGUAGE_MISMATCH_WEIGHT / 15;
			else
				return 0;
		}
		if (englishInGroup && language == Language.GERMAN || germanInGroup && language == Language.ENGLISH)
			return LANGUAGE_MISMATCH_WEIGHT;

		return LANGUAGE_MISMATCH_WEIGHT / 15;
	}

	private double relationshipWeight(final Function<Participant, Set<Participant>> relationshipFunction,
			final Set<Participant> particpantsAlreadyInGroup, final double singleWeight) {
		final HashSet<Participant> relationshipAlreadyInGroup = new HashSet<>(relationshipFunction.apply(this));
		relationshipAlreadyInGroup.retainAll(particpantsAlreadyInGroup);
		final long participantsHavingMeAsRelation = particpantsAlreadyInGroup.stream()
				.filter(p -> relationshipFunction.apply(p).contains(this)).count();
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
		randomize(1);
	}

	/** Sets a new random weight between 0 and {@code scale}. A larger scale gives more varied groups. */
	public void randomize(final double scale) {
		randomWeight = RandomDoublesSingleton.instance().next() * scale;
	}

	public Language language() {
		return language;
	}

	public Set<Participant> friends() {
		return UnmodifiableSet.unmodifiableSet(friends);
	}

	public Set<Participant> enemies() {
		return UnmodifiableSet.unmodifiableSet(enemies);
	}

	public boolean wasPairedWith(final Participant other) {
		return alreadyPaired.contains(other);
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
