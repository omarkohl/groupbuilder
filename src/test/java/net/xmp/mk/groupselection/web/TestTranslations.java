package net.xmp.mk.groupselection.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Test;

/** Every text in the UI and every UserError has a German translation with the same placeholders. */
public class TestTranslations {

	private static final Path WEB = Path.of("src/main/resources/web");
	private static final Path JAVA = Path.of("src/main/java");
	private static final Pattern JS_CALL = Pattern.compile("\\bt\\(\\s*'((?:[^'\\\\]|\\\\.)*)'");
	private static final Pattern HTML_ATTR = Pattern.compile("data-i18n(?:-[\\w-]+)?=(?:\"([^\"]*)\"|'([^']*)')");
	private static final Pattern JAVA_CALL = Pattern.compile("UserError\\.\\w+\\(\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
	private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\w+)}");

	private static Set<String> usedKeys() throws IOException {
		final Set<String> keys = new LinkedHashSet<>();
		try (Stream<Path> files = Files.list(WEB)) {
			for (final Path file : files.filter(f -> !f.getFileName().toString().equals("de.js")).toList()) {
				final String text = Files.readString(file);
				collect(JS_CALL, text, keys, k -> k.replace("\\'", "'"));
				final Matcher m = HTML_ATTR.matcher(text);
				while (m.find()) {
					keys.add(m.group(1) != null ? m.group(1) : m.group(2));
				}
			}
		}
		try (Stream<Path> files = Files.walk(JAVA)) {
			for (final Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
				collect(JAVA_CALL, Files.readString(file), keys, k -> k.replace("\\\"", "\""));
			}
		}
		return keys;
	}

	private static void collect(final Pattern pattern, final String text, final Set<String> keys,
			final java.util.function.UnaryOperator<String> unescape) {
		final Matcher m = pattern.matcher(text);
		while (m.find()) {
			keys.add(unescape.apply(m.group(1)));
		}
	}

	private static Set<String> placeholders(final String text) {
		final Matcher m = PLACEHOLDER.matcher(text);
		final Set<String> result = new LinkedHashSet<>();
		while (m.find()) {
			result.add(m.group(1));
		}
		return result;
	}

	@Test
	public void everyTextHasGermanTranslation() throws IOException {
		final Set<String> used = usedKeys();
		assertThat(used).hasSizeGreaterThan(100);
		assertThat(Messages.german().keySet()).containsAll(used);
	}

	@Test
	public void noUnusedTranslations() throws IOException {
		final List<String> unused = new ArrayList<>(Messages.german().keySet());
		unused.removeAll(usedKeys());
		assertThat(unused).isEmpty();
	}

	@Test
	public void placeholdersMatch() {
		final Map<String, String> german = Messages.german();
		final List<String> wrong = german.entrySet().stream()
				.filter(e -> !placeholders(e.getKey()).equals(placeholders(e.getValue()))).map(Map.Entry::getKey)
				.collect(Collectors.toList());
		assertThat(wrong).isEmpty();
	}

	@Test
	public void serverTranslatesErrors() {
		assertThat(Messages.text("de", "You can choose at most {n} people to avoid.", Map.of("n", 3)))
				.isEqualTo("Du kannst höchstens 3 Personen mit „Lieber nicht“ wählen.");
		assertThat(Messages.text("en", "Unknown topic.", Map.of())).isEqualTo("Unknown topic.");
		assertThat(Messages.language(null, "de-DE,de;q=0.9")).isEqualTo("de");
		assertThat(Messages.language("en", "de-DE")).isEqualTo("en");
	}
}
