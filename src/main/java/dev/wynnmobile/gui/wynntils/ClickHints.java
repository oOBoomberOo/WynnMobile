package dev.wynnmobile.gui.wynntils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads tooltip lines like "Right click to open this lootrun on map", "Shift+Right click to remove
 * this lootrun" or "[middle-click icon] Click to view on map" and turns them into named actions,
 * so a hold menu can say "Open this lootrun on map" instead of "Right-click".
 */
public final class ClickHints {
	/** A click a menu entry stands for. */
	public record Hint(String label, int button, int mods) {}

	private static final String MOD = "(shift|alt|ctrl|control)";
	private static final Pattern LINE = Pattern.compile(
		"(?i)^(?:" + MOD + "\\s*[-+ ]\\s*)?(left|right|middle)\\s*[- ]?\\s*click(?:\\s+click)?(?:\\s+(?:on|here|while)\\b[^,]*?)?\\s+to\\s+(.+?)[.!]?$");
	/** "Shift-Middle click" style, where the modifier and the button are glued together. */
	private static final Pattern GLUED = Pattern.compile("(?i)^" + MOD + "\\s*[-+]\\s*(left|right|middle)");

	private ClickHints() {}

	public static List<Hint> parse(List<String> lines) {
		Map<String, Hint> out = new LinkedHashMap<>();
		for (int li = 0; li < lines.size(); li++) {
			String line = lines.get(li).replaceAll("^[^A-Za-z]+", "").trim();
			// Long hints wrap; a following line that starts in lower case continues this one.
			while (li + 1 < lines.size() && lines.get(li + 1).matches("^[a-z].*") && LINE.matcher(line).find()) {
				line = line + " " + lines.get(++li).trim();
			}
			Matcher m = LINE.matcher(line);
			if (!m.find()) continue;
			int mods = 0;
			if (m.group(1) != null) mods = modifier(m.group(1));
			else {
				Matcher g = GLUED.matcher(line);
				if (g.find()) mods = modifier(g.group(1));
			}
			int button = switch (m.group(2).toLowerCase(Locale.ROOT)) {
				case "right" -> ScreenInput.RIGHT;
				case "middle" -> ScreenInput.MIDDLE;
				default -> ScreenInput.LEFT;
			};
			// A plain left click is what a tap already does; only offer it with a modifier.
			if (button == ScreenInput.LEFT && mods == 0) continue;
			String label = label(m.group(3));
			if (label.isEmpty()) continue;
			out.putIfAbsent(button + ":" + mods, new Hint(label, button, mods));
		}
		return new ArrayList<>(out.values());
	}

	private static int modifier(String s) {
		return switch (s.toLowerCase(Locale.ROOT)) {
			case "shift" -> ScreenInput.SHIFT;
			case "alt" -> ScreenInput.ALT;
			default -> ScreenInput.CTRL;
		};
	}

	private static String label(String action) {
		String s = action.trim();
		if (s.length() > 40) s = s.substring(0, 39).trim() + "…";
		return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}
}
