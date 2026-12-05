package net.xmp.mk.groupselection.web;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.ObjectMapper;

import net.xmp.mk.groupselection.Group;
import net.xmp.mk.groupselection.Participant;
import net.xmp.mk.groupselection.Participant.Language;
import net.xmp.mk.groupselection.Selector;
import net.xmp.mk.groupselection.web.EventData.GroupData;
import net.xmp.mk.groupselection.web.EventData.GroupLanguage;
import net.xmp.mk.groupselection.web.EventData.ParticipantData;
import net.xmp.mk.groupselection.web.EventData.Quality;
import net.xmp.mk.groupselection.web.EventData.RoundData;

/** Connects the stored event to the grouping algorithm. */
public final class GroupingService {

	/** Alphabetical, case and accents do not count, as on the pages. */
	private static final Collator BY_NAME = Collator.getInstance(Locale.ROOT);
	static {
		BY_NAME.setStrength(Collator.PRIMARY);
	}

	/** Most attempts for one proposal. */
	static final int ATTEMPTS = 400;
	/** Stop earlier when the attempts take longer than this. */
	static final long TIME_BUDGET_MILLIS = 3000;

	/**
	 * Ranks rounds: fewer broken "Avoid" wishes first, then fewer language conflicts, more met "Together" wishes,
	 * more preferred topics, and fewer repeated pairs.
	 */
	static final Comparator<Quality> BEST_FIRST = Comparator.<Quality>comparingInt(q -> q.avoidBroken)
			.thenComparingInt(q -> q.languageConflicts).thenComparingInt(q -> -q.togetherMet)
			.thenComparingInt(q -> -q.topicMet).thenComparingInt(q -> q.repeatedPairs);

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private GroupingService() {
	}

	/** Makes groups for the round after all accepted rounds. */
	public static RoundData proposeNextRound(final EventData event) {
		return proposeNextRound(event, null);
	}

	/**
	 * Tries many groupings for the round after all accepted rounds and returns the best one. If {@code other} is
	 * given, a different grouping is returned when one was found.
	 */
	public static RoundData proposeNextRound(final EventData event, final RoundData other) {
		return proposeNextRound(event, other, ATTEMPTS);
	}

	static RoundData proposeNextRound(final EventData event, final RoundData other, final int attempts) {
		final Map<String, Participant> byId = buildParticipants(event);
		replay(byId, event.rounds);
		final Map<Participant, String> idOf = new HashMap<>();
		byId.forEach((id, p) -> idOf.put(p, id));
		final Set<Set<String>> otherPartition = other == null ? null : partition(other);

		final Selector selector = new Selector(event.maxGroupSize);
		selector.addParticipants(byId.values());
		final long deadline = System.currentTimeMillis() + TIME_BUDGET_MILLIS;
		RoundData best = null;
		RoundData same = null; // Used only if every attempt gives the same grouping as "other"
		for (int attempt = 0; attempt < attempts; attempt++) {
			if (attempt > 0 && System.currentTimeMillis() > deadline) {
				break;
			}
			// Small random weights only break ties. Larger ones also explore different groupings.
			final double scale = 1 + attempt % 8;
			byId.values().forEach(p -> p.randomize(scale));
			final RoundData candidate = toRound(event, selector.makeGroups(), idOf);
			if (otherPartition != null && otherPartition.equals(partition(candidate))) {
				same = candidate;
			} else if (best == null || BEST_FIRST.compare(candidate.quality, best.quality) < 0) {
				best = candidate;
			}
		}
		return best != null ? best : same;
	}

	/** Tells the participants about the groups they were in. */
	private static void replay(final Map<String, Participant> byId, final List<RoundData> rounds) {
		for (final RoundData round : rounds) {
			for (final GroupData group : round.groups) {
				final List<Participant> members = group.members.stream().map(byId::get).filter(Objects::nonNull)
						.collect(Collectors.toList());
				final Group done = new Group(members, group.topic);
				members.forEach(m -> m.accountForGroupParticipation(done));
			}
		}
	}

	/**
	 * Puts a person who came late into a group of the last round. The best group has no broken "Avoid" wish, no
	 * language conflict and few members.
	 */
	public static void addToLastRound(final EventData event, final String id) {
		if (event.rounds.isEmpty()) {
			throw UserError.conflict("There is no round yet.");
		}
		final RoundData last = event.rounds.get(event.rounds.size() - 1);
		if (last.groups.stream().anyMatch(g -> g.members.contains(id))) {
			throw UserError.conflict("This person is already in a group of the last round.");
		}
		final Map<String, Participant> byId = buildParticipants(event);
		final List<RoundData> earlier = event.rounds.subList(0, event.rounds.size() - 1);
		replay(byId, earlier);
		final Participant person = byId.get(id);
		if (person == null) {
			throw UserError.conflict("This person is marked as not here.");
		}
		final Comparator<Quality> order = Comparator.<Quality>comparingInt(q -> q.avoidBroken)
				.thenComparingInt(q -> q.languageConflicts);
		GroupData bestGroup = null;
		Quality bestQuality = null;
		for (final GroupData group : last.groups) {
			final List<Participant> members = new ArrayList<>(members(group, byId));
			members.add(person);
			final Quality quality = quality(List.of(new Group(members, group.topic)));
			final int cmp = bestQuality == null ? -1 : order.compare(quality, bestQuality);
			if (cmp < 0 || cmp == 0 && group.members.size() < bestGroup.members.size()) {
				bestGroup = group;
				bestQuality = quality;
			}
		}
		bestGroup.members.add(id);
		bestGroup.members.sort(Comparator.comparing(m -> event.participantById(m).map(p -> p.name).orElse("")));
		bestGroup.language = languageOf(event, bestGroup.members);
		rescore(last, byId);
	}

	/** Recalculates the score of a round. Earlier rounds must already be replayed. */
	private static void rescore(final RoundData round, final Map<String, Participant> byId) {
		final List<Group> groups = round.groups.stream().map(g -> new Group(members(g, byId), g.topic))
				.collect(Collectors.toList());
		round.quality = quality(groups);
		round.conflicts = round.quality.avoidBroken;
	}

	private static List<Participant> members(final GroupData group, final Map<String, Participant> byId) {
		return group.members.stream().map(byId::get).filter(Objects::nonNull).collect(Collectors.toList());
	}

	private static Set<Set<String>> partition(final RoundData round) {
		return round.groups.stream().map(g -> Set.copyOf(g.members)).collect(Collectors.toSet());
	}

	private static RoundData toRound(final EventData event, final List<Group> groups,
			final Map<Participant, String> idOf) {
		final RoundData result = new RoundData();
		for (final Group group : groups) {
			final GroupData data = new GroupData();
			data.topic = group.topic();
			data.members = group.participants().stream().sorted(Comparator.comparing(Participant::name, BY_NAME))
					.map(idOf::get).collect(Collectors.toList());
			data.language = languageOf(event, data.members);
			result.groups.add(data);
			result.conflicts += group.mutualEnemiesCount();
		}
		result.quality = quality(groups);
		return result;
	}

	/** Measures how well the groups meet the wishes. Earlier rounds must already be replayed. */
	static Quality quality(final List<Group> groups) {
		final Quality quality = new Quality();
		for (final Group group : groups) {
			final Set<Participant> members = group.participants();
			final boolean german = members.stream().anyMatch(p -> p.language() == Language.GERMAN);
			final boolean english = members.stream().anyMatch(p -> p.language() == Language.ENGLISH);
			for (final Participant p : members) {
				quality.avoidBroken += p.enemyCountInGroup(group);
				for (final Participant friend : p.friends()) {
					quality.togetherTotal++;
					if (members.contains(friend)) {
						quality.togetherMet++;
					}
				}
				if (german && english && p.language() != Language.BOTH) {
					quality.languageConflicts++;
				}
				if (!p.preferredTopics().isEmpty()) {
					quality.topicTotal++;
					if (p.preferredTopics().contains(group.topic())) {
						quality.topicMet++;
					}
				}
				for (final Participant q : members) {
					if (p.name().compareTo(q.name()) < 0 && p.wasPairedWith(q)) {
						quality.repeatedPairs++;
					}
				}
			}
		}
		return quality;
	}

	/** True if both events give the same input to the grouping, so that a proposal for one fits the other. */
	static boolean sameInput(final EventData a, final EventData b) {
		return a.maxGroupSize == b.maxGroupSize && a.topics.equals(b.topics)
				&& groupingInput(a).equals(groupingInput(b))
				&& MAPPER.valueToTree(a.rounds).equals(MAPPER.valueToTree(b.rounds));
	}

	private static List<List<Object>> groupingInput(final EventData event) {
		return event.participants.stream()
				.map(p -> List.<Object>of(p.id, p.name, p.language, p.friends, p.enemies, p.topics, p.absent))
				.collect(Collectors.toList());
	}

	/** Derives the group language from the language that each member wants. */
	public static GroupLanguage languageOf(final EventData event, final List<String> memberIds) {
		final Set<Language> wanted = memberIds.stream().map(event::participantById).flatMap(Optional::stream)
				.map(p -> p.language).filter(l -> l != Language.BOTH).collect(Collectors.toSet());
		if (wanted.size() > 1) {
			return GroupLanguage.MIXED;
		}
		if (wanted.contains(Language.GERMAN)) {
			return GroupLanguage.GERMAN;
		}
		return wanted.contains(Language.ENGLISH) ? GroupLanguage.ENGLISH : GroupLanguage.ANY;
	}

	/** Sets the language of groups that were stored before groups had a language. */
	public static void fillMissingLanguages(final EventData event) {
		final List<RoundData> rounds = new ArrayList<>(event.rounds);
		if (event.proposal != null) {
			rounds.add(event.proposal);
		}
		rounds.stream().flatMap(r -> r.groups.stream()).filter(g -> g.language == null)
				.forEach(g -> g.language = languageOf(event, g.members));
	}

	private static Map<String, Participant> buildParticipants(final EventData event) {
		// Only people who are here. Wishes about absent people do not count.
		final List<ParticipantData> present = event.participants.stream().filter(p -> !p.absent)
				.collect(Collectors.toList());
		final Map<String, Participant> byId = new LinkedHashMap<>();
		for (final ParticipantData data : present) {
			byId.put(data.id, new Participant(data.name));
		}
		final Set<String> validTopics = new HashSet<>(event.topics);
		for (final ParticipantData data : present) {
			final Participant participant = byId.get(data.id);
			participant.setLanguage(data.language);
			participant.addPreferredTopics(
					data.topics.stream().filter(validTopics::contains).collect(Collectors.toList()));
			participant.addFriends(resolve(data.friends, byId));
			participant.addEnemies(resolve(data.enemies, byId), Integer.MAX_VALUE);
		}
		return byId;
	}

	private static List<Participant> resolve(final List<String> ids, final Map<String, Participant> byId) {
		final List<Participant> result = new ArrayList<>();
		for (final String id : ids) {
			final Participant participant = byId.get(id);
			if (participant != null) {
				result.add(participant);
			}
		}
		return result;
	}
}
