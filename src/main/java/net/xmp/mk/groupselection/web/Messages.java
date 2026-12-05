package net.xmp.mk.groupselection.web;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Translates texts for the user. The browser and the server use the same dictionary: web/de.js. */
public final class Messages {

	private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\w+)}");
	private static final Map<String, String> GERMAN = load();

	private Messages() {
	}

	/** The JSON object in de.js, as a map from English to German. */
	static Map<String, String> german() {
		return GERMAN;
	}

	public static String text(final String lang, final String english, final Map<String, Object> params) {
		final String text = "de".equals(lang) ? GERMAN.getOrDefault(english, english) : english;
		final Matcher m = PLACEHOLDER.matcher(text);
		final StringBuilder result = new StringBuilder();
		while (m.find()) {
			final Object value = params.get(m.group(1));
			m.appendReplacement(result, Matcher.quoteReplacement(value == null ? m.group() : String.valueOf(value)));
		}
		return m.appendTail(result).toString();
	}

	/** The language of the request: X-Lang from the pages, else Accept-Language. */
	public static String language(final String xLang, final String acceptLanguage) {
		if ("de".equals(xLang) || "en".equals(xLang)) {
			return xLang;
		}
		return acceptLanguage != null && acceptLanguage.toLowerCase().startsWith("de") ? "de" : "en";
	}

	private static Map<String, String> load() {
		try (InputStream in = Messages.class.getClassLoader().getResourceAsStream("web/de.js")) {
			final String js = new String(in.readAllBytes(), StandardCharsets.UTF_8);
			final String json = js.substring(js.indexOf('{'), js.lastIndexOf('}') + 1);
			return new ObjectMapper().readValue(json, new TypeReference<Map<String, String>>() {
			});
		} catch (final IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
