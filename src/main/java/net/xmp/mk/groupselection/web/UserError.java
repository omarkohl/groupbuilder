package net.xmp.mk.groupselection.web;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * An error that the user must see. The English text is also the key for the translation (see web/de.js). It can
 * contain {name} placeholders.
 */
public class UserError extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public final int status;
	public final String text;
	/** Not serialized: the error is never sent outside this process. */
	public final transient Map<String, Object> params;

	private UserError(final int status, final String text, final Object... params) {
		super(text);
		this.status = status;
		this.text = text;
		this.params = new LinkedHashMap<>();
		for (int i = 0; i + 1 < params.length; i += 2) {
			this.params.put(String.valueOf(params[i]), params[i + 1]);
		}
	}

	/** Wrong input: HTTP 400. Params are name, value, name, value, … */
	public static UserError bad(final String text, final Object... params) {
		return new UserError(400, text, params);
	}

	/** Not possible in the current state: HTTP 409. */
	public static UserError conflict(final String text, final Object... params) {
		return new UserError(409, text, params);
	}

	public static UserError tooMany(final String text, final Object... params) {
		return new UserError(429, text, params);
	}
}
