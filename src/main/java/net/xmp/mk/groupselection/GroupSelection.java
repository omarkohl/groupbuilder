package net.xmp.mk.groupselection;

import java.io.Console;
import java.io.IOException;
import java.util.Collection;
import java.util.List;

public class GroupSelection {

	private final Console console = System.console();
	private static final int MAX_GROUP_SIZE = 6;
	private String apiKey;

	public GroupSelection(final String apiKey) {
		this.apiKey = apiKey;
	}

	public static void main(final String[] args) throws IOException {
		final GroupSelection formFileReader = new GroupSelection(args[0]);
		formFileReader.read();
	}

	public void read() throws IOException {
		final FormParser formParser = new FormParser(apiKey);
		final Collection<Participant> participants = formParser.parse();
		final Selector selector = new Selector(MAX_GROUP_SIZE);
		selector.addParticipants(participants);
		String input;
		do {
			List<Group> groups = selector.makeGroups();
			final int matchedEnemiesCount = groups.stream().mapToInt(g -> g.mutualEnemiesCount()).reduce(0, Integer::sum);
			if (matchedEnemiesCount > 0) {
				do {
					System.out.println("\nNumber of matches in this selection which should be avoided: " + matchedEnemiesCount);
					System.out.println("Do you want to match (a)gain or p(rint) anayay?");
					input = console.readLine();
					if ("a".equals(input)) {
						selector.resetAllRandomNumbers();
						groups = selector.makeGroups();
					}
				} while (matchedEnemiesCount > 0 && "a".equals(input));
			}
			printGroups(groups);
			System.out.println("\nDo you want a (n)ext grouping or (q)uit?");
			input = console.readLine();
			removeUsedTopicsAndReinitializeRandomWeight(groups);
		} while ("n".equals(input));

	}

	private void printGroups(final List<Group> groups) {
		char groupId = 'A';
		for (final Group group : groups) {
			group.print(groupId);
			groupId++;
		}
	}

	private void removeUsedTopicsAndReinitializeRandomWeight(final List<Group> groups) {
		for (final Group group : groups) {
			for (final Participant participant : group.participants()) {
				participant.accountForGroupParticipation(group);
			}
		}
	}

}
