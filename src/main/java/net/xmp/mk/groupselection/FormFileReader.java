package net.xmp.mk.groupselection;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class FormFileReader {

	private final Path names;
	private final Path preferences;

	public FormFileReader(String names, String preferences) {
		this.names = Paths.get(names);
		this.preferences = Paths.get(preferences);
	}

	public void read() throws IOException {
		final FormParser formParser = new FormParser(Files.readAllLines(names), Files.readAllLines(preferences));
		final List<Participant> participants = formParser.parse();
		final Selector selector = new Selector(6);
		selector.addParticipants(participants);
		final List<Group> groups = selector.makeGroups();

	}

}
