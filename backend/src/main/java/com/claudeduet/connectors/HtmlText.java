package com.claudeduet.connectors;

import java.util.List;

import org.springframework.web.util.HtmlUtils;

/** Turns HTML, or text that may contain some, into plain text. The result is still untrusted. */
public final class HtmlText {

	private HtmlText() {
	}

	/** Goes through the text once, because it can be long and written to be slow to read. */
	public static String read(String html) {
		StringBuilder text = new StringBuilder();
		int position = 0;
		while (position < html.length()) {
			int tag = html.indexOf('<', position);
			if (tag < 0) {
				text.append(html, position, html.length());
				break;
			}
			text.append(html, position, tag);
			if (startsTag(html, tag)) {
				text.append(' ');
				position = end(html, tag);
			}
			else {
				text.append('<');
				position = tag + 1;
			}
		}
		return HtmlUtils.htmlUnescape(text.toString());
	}

	/** As in browsers, so that "a < b" stays text. */
	private static boolean startsTag(String html, int position) {
		char next = (position + 1 < html.length()) ? html.charAt(position + 1) : ' ';
		return next == '/' || next == '!' || next == '?' || (next >= 'a' && next <= 'z') || (next >= 'A' && next <= 'Z');
	}

	/** The position after a tag, or after the whole element when its content is not text for the reader. */
	private static int end(String html, int tag) {
		if (html.startsWith("<!--", tag)) {
			return after(html, "-->", tag);
		}
		for (String name : List.of("style", "script", "title")) {
			if (html.regionMatches(true, tag + 1, name, 0, name.length())) {
				return after(html, ">", after(html, "</" + name, tag));
			}
		}
		return after(html, ">", tag);
	}

	private static int after(String html, String mark, int from) {
		for (int i = from; i <= html.length() - mark.length(); i++) {
			if (html.regionMatches(true, i, mark, 0, mark.length())) {
				return i + mark.length();
			}
		}
		return html.length();
	}

}
