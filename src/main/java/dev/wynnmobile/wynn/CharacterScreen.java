package dev.wynnmobile.wynn;

import net.minecraft.network.chat.Component;

/**
 * Wynncraft's character selection and creation are scenes in the world, not menus. Their action
 * bar names the controls (the text Wynntils' CharacterSelection/CreationSegmentMatcher match):
 * selection: "Left-Click to play", "Right-Click to switch" (opens the character list);
 * creation: "Left-Click to select", "Scroll up/down to browse", optional "Right-Click to return".
 */
public final class CharacterScreen {
	public enum Mode { NONE, SELECT, CREATE }

	private static final long TIMEOUT_MS = 3000;
	private static Mode mode = Mode.NONE;
	private static boolean canReturn;
	private static long lastSeen;

	private CharacterScreen() {}

	public static Mode mode() {
		if (mode != Mode.NONE && System.currentTimeMillis() - lastSeen > TIMEOUT_MS) mode = Mode.NONE;
		return dev.wynnmobile.config.WMConfig.get().characterScreenControls ? mode : Mode.NONE;
	}

	public static boolean active() {
		return mode() != Mode.NONE;
	}

	/** Character creation offers "Right-Click to return" (back to selection). */
	public static boolean canReturn() {
		return canReturn;
	}

	static void onActionBar(Component msg) {
		String s = msg == null ? "" : msg.getString();
		if (s.contains("Left-Click to play") && s.contains("Right-Click to switch")) {
			mode = Mode.SELECT;
			lastSeen = System.currentTimeMillis();
		} else if (s.contains("Left-Click to select") && s.contains("Scroll up/down to browse")) {
			mode = Mode.CREATE;
			canReturn = s.contains("Right-Click to return");
			lastSeen = System.currentTimeMillis();
		}
	}

	public static void reset() {
		mode = Mode.NONE;
	}
}
