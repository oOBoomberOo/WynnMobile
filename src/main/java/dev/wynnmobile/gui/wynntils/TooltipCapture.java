package dev.wynnmobile.gui.wynntils;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.FormattedCharSequence;

/**
 * The tooltip lines drawn during the current frame of a screen. Tooltips name what each click
 * does ("Middle click to view on map"), so a hold menu can offer those actions by name.
 */
public final class TooltipCapture {
	private static final int MAX = 120;
	private static List<FormattedCharSequence> current = new ArrayList<>();
	private static List<FormattedCharSequence> last = List.of();
	static boolean enabled;

	private TooltipCapture() {}

	public static void line(FormattedCharSequence text) {
		if (enabled && current.size() < MAX) current.add(text);
	}

	/** Ends a frame: its lines become the "last frame" set. */
	static void endFrame() {
		last = current;
		current = new ArrayList<>();
	}

	static List<String> lastFrameText() {
		List<String> out = new ArrayList<>();
		for (FormattedCharSequence seq : last) out.add(plain(seq));
		return out;
	}

	/**
	 * The text of a line. Wynncraft's keybind font draws mouse buttons and keys as private-use
	 * characters (the same ones Wynntils uses); they become words here.
	 */
	static String plain(FormattedCharSequence seq) {
		StringBuilder sb = new StringBuilder();
		seq.accept((index, style, cp) -> {
			switch (cp) {
				case 0xF000 -> sb.append(" Left-click ");
				case 0xF001 -> sb.append(" Right-click ");
				case 0xF002 -> sb.append(" Middle-click ");
				case 0xF004 -> sb.append(" Shift ");
				default -> {
					if (cp >= 0xE000 && cp <= 0xF8FF) sb.append(' '); // other icon glyphs
					else sb.appendCodePoint(cp);
				}
			}
			return true;
		});
		return sb.toString().replaceAll("\\s+", " ").trim();
	}
}
