package net.xmp.mk.groupselection.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.xmp.mk.groupselection.Participant.Language;

/** Complete persisted state of one group building event. */
public class EventData {

	public enum Phase {
		/** Participants can register and edit their preferences. */
		OPEN,
		/** Preferences are frozen. */
		CLOSED
	}

	public String title = "Group Selection";
	public String description = "";
	public List<String> topics = new ArrayList<>();
	/** Optional places for the groups, in order: group A gets the first one. */
	public List<String> locations = new ArrayList<>();
	public int maxGroupSize = 6;
	public int maxEnemies = 3;
	public boolean selfRegistration = true;
	public Phase phase = Phase.OPEN;
	public boolean resultsPublished = false;
	/** Address that people use to open the app, for example https://laptop.tail1234.ts.net. Empty: not set. */
	public String baseUrl = "";
	/** If not empty, people need this code to join and to see names and groups. */
	public String joinCode = "";

	/** True if the code opens the event: no code is set, or the code is right (case is ignored). */
	public boolean codeMatches(final String code) {
		return joinCode.isEmpty() || code != null && joinCode.equalsIgnoreCase(code.trim());
	}
	public List<ParticipantData> participants = new ArrayList<>();
	public List<RoundData> rounds = new ArrayList<>();
	/** Not yet accepted grouping for the next round, or null. */
	public RoundData proposal;
	/** Countdown of the running round, or null. */
	public Timer timer;

	/** A countdown for one round. The admin starts, pauses and resumes it. */
	public static class Timer {
		/** Number of the round, from 1. */
		public int round;
		public boolean running;
		/** When the time is up, in epoch milliseconds. Only valid while running. */
		public long endsAt;
		/** Time left while paused. */
		public long remainingMillis;

		public long remaining(final long now) {
			return running ? Math.max(0, endsAt - now) : remainingMillis;
		}
	}

	/** The place of the group with this index, or null. */
	public String locationOf(final int groupIndex) {
		return groupIndex < locations.size() ? locations.get(groupIndex) : null;
	}

	public Optional<ParticipantData> participantById(final String id) {
		return participants.stream().filter(p -> p.id.equals(id)).findFirst();
	}

	public Optional<ParticipantData> participantByToken(final String token) {
		if (token == null || token.isBlank()) {
			return Optional.empty();
		}
		return participants.stream().filter(p -> token.equals(p.token)).findFirst();
	}

	public Optional<ParticipantData> participantByName(final String name) {
		return participants.stream().filter(p -> p.name.equalsIgnoreCase(name.trim())).findFirst();
	}

	public static class ParticipantData {
		public String id;
		public String name;
		/** Secret of the person who claimed this name, or null if not yet claimed. */
		public String token;
		public boolean submitted;
		public List<String> friends = new ArrayList<>();
		public List<String> enemies = new ArrayList<>();
		public List<String> topics = new ArrayList<>();
		public Language language = Language.BOTH;
		/** Not at the event. Absent people are not put in new groups. */
		public boolean absent;
	}

	public static class RoundData {
		public List<GroupData> groups = new ArrayList<>();
		/** Number of broken "Avoid" wishes. */
		public int conflicts;
		/** How well the round meets the wishes. Null for rounds made before this was added. */
		public Quality quality;
		/** Length of the round for the timer, or 0 if not set yet. */
		public int minutes;
	}

	/** How well a round meets the wishes of its members. */
	public static class Quality {
		/** "Avoid" wishes where both people are in the same group. */
		public int avoidBroken;
		/** People who want a language and share a group with somebody who wants the other one. */
		public int languageConflicts;
		public int togetherMet;
		public int togetherTotal;
		/** People who still have a preferred topic, and how many of them got one. */
		public int topicMet;
		public int topicTotal;
		/** Pairs of people who were in the same group in an earlier round. */
		public int repeatedPairs;
	}

	/** The language a group speaks. MIXED means members want different languages. */
	public enum GroupLanguage {
		GERMAN, ENGLISH, ANY, MIXED
	}

	public static class GroupData {
		public String topic;
		/** Set when the group is made, so later changes to preferences do not change it. */
		public GroupLanguage language;
		public List<String> members = new ArrayList<>();
	}
}
