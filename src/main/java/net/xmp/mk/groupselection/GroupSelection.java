package net.xmp.mk.groupselection;

import java.io.Console;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class GroupSelection {

	private final Path names;
	private final Path preferences;
	private final Console console = System.console();
	private static final int MAX_GROUP_SIZE = 6;

	public GroupSelection(final String names, final String preferences) {
		this.names = Paths.get(names);
		this.preferences = Paths.get(preferences);
	}

	public static void main(final String[] args) throws IOException {
		final GroupSelection formFileReader = new GroupSelection(args[0], args[1]);
		formFileReader.read();
	}

	public void read() throws IOException {
		final FormParser formParser = new FormParser(readLinesSkippingHeader(names), readLinesSkippingHeader(preferences));
		final List<Participant> participants = formParser.parse();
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

	private List<String> readLinesSkippingHeader(final Path path) throws IOException {
		try (Stream<String> lines = Files.lines(path)) {
			return lines.skip(1).collect(Collectors.toList());
		}
	}

}
