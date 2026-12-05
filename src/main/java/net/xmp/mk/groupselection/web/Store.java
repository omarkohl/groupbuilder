package net.xmp.mk.groupselection.web;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Function;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;

/** Keeps the event in memory and writes every change to a JSON file. */
public class Store {

	private static final ObjectMapper MAPPER = JsonMapper.builder()
			.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
			.configure(SerializationFeature.INDENT_OUTPUT, true).build();

	private final Path file;
	private EventData data;

	public Store(final Path file) {
		this.file = file;
		try {
			data = Files.exists(file) ? MAPPER.readValue(file.toFile(), EventData.class) : new EventData();
			GroupingService.fillMissingLanguages(data);
		} catch (final IOException e) {
			throw new UncheckedIOException("Cannot read " + file, e);
		}
	}

	/** Reads the state. The function must not modify it. */
	public synchronized <T> T read(final Function<EventData, T> reader) {
		return reader.apply(data);
	}

	/** Returns a deep copy of the state, for long calculations outside the lock. */
	public synchronized EventData snapshot() {
		return MAPPER.convertValue(data, EventData.class);
	}

	/** Modifies the state and persists it. Nothing is persisted if the function throws. */
	public synchronized <T> T update(final Function<EventData, T> updater) {
		final EventData copy = MAPPER.convertValue(data, EventData.class);
		final T result = updater.apply(copy);
		save(copy);
		data = copy;
		return result;
	}

	public synchronized void replace(final EventData newData) {
		save(newData);
		data = newData;
	}

	private void save(final EventData newData) {
		try {
			if (file.getParent() != null) {
				Files.createDirectories(file.getParent());
			}
			final Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			MAPPER.writeValue(tmp.toFile(), newData);
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (final IOException e) {
			throw new UncheckedIOException("Cannot write " + file, e);
		}
	}
}
