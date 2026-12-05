package net.xmp.mk.groupselection.web;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import net.xmp.mk.groupselection.Group;
import net.xmp.mk.groupselection.Participant;
import net.xmp.mk.groupselection.Participant.Language;
import net.xmp.mk.groupselection.Selector;
import net.xmp.mk.groupselection.web.EventData.GroupData;
import net.xmp.mk.groupselection.web.EventData.GroupLanguage;
import net.xmp.mk.groupselection.web.EventData.ParticipantData;
import net.xmp.mk.groupselection.web.EventData.RoundData;

/** Connects the stored event to the grouping algorithm. */
public final class GroupingService {

	private GroupingService() {
	}

	/** Makes groups for the round after all accepted rounds. */
	public static RoundData proposeNextRound(final EventData event) {
		final Map<String, Participant> byId = buildParticipants(event);
		for (final RoundData round : event.rounds) {
			for (final GroupData group : round.groups) {
				final List<Participant> members = group.members.stream().map(byId::get).filter(Objects::nonNull)
						.collect(Collectors.toList());
				final Group done = new Group(members, group.topic);
				members.forEach(m -> m.accountForGroupParticipation(done));
			}
		}
		final Map<Participant, String> idOf = new HashMap<>();
		byId.forEach((id, p) -> idOf.put(p, id));

		final Selector selector = new Selector(event.maxGroupSize);
		selector.addParticipants(byId.values());
		final RoundData result = new RoundData();
		for (final Group group : selector.makeGroups()) {
			final GroupData data = new GroupData();
			data.topic = group.topic();
			data.members = group.participants().stream().sorted(Comparator.comparing(Participant::name))
					.map(idOf::get).collect(Collectors.toList());
			data.language = languageOf(event, data.members);
			result.groups.add(data);
			result.conflicts += group.mutualEnemiesCount();
		}
		return result;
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
		final Map<String, Participant> byId = new LinkedHashMap<>();
		for (final ParticipantData data : event.participants) {
			byId.put(data.id, new Participant(data.name));
		}
		final Set<String> validTopics = new HashSet<>(event.topics);
		for (final ParticipantData data : event.participants) {
			final Participant participant = byId.get(data.id);
			participant.setLanguage(data.language);
			participant.addPreferredTopics(
					data.topics.stream().filter(validTopics::contains).collect(Collectors.toList()));
			participant.addFriends(resolve(data.friends, byId));
			participant.addEnemies(resolve(data.enemies, byId));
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
