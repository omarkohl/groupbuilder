package net.xmp.mk.groupselection;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class FormFileReader {

	private final Path names;
	private final Path preferences;

	private static final int MAX_GROUP_SIZE = 6;

	public FormFileReader(final String names, final String preferences) {
		this.names = Paths.get(names);
		this.preferences = Paths.get(preferences);
	}

	public static void main(final String[] args) throws IOException {
		final FormFileReader formFileReader = new FormFileReader(args[0], args[1]);
		formFileReader.read();
	}

	public void read() throws IOException {
		final FormParser formParser = new FormParser(readLinesSkippingHeader(names), readLinesSkippingHeader(preferences));
		final List<Participant> participants = formParser.parse();
		final Selector selector = new Selector(MAX_GROUP_SIZE);
		selector.addParticipants(participants);
		final List<Group> groups = selector.makeGroups();
		char groupId = 'A';
		for (final Group group : groups) {
			group.print(groupId);
			groupId++;
		}

	}

	private List<String> readLinesSkippingHeader(final Path path) throws IOException {
		try (Stream<String> lines = Files.lines(path)) {
			return lines.skip(1).collect(Collectors.toList());
		}
	}

}
