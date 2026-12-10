package dev.wynnmobile.wynn;

import java.util.Optional;
import net.minecraft.network.chat.Component;
//? if >=1.21.9 {
import net.minecraft.network.chat.FontDescription;
//?}
import net.minecraft.network.chat.Style;

/**
 * Knows whether a Wynncraft NPC dialogue is on screen. Wynncraft draws dialogue in the action bar
 * with its own fonts (hud/dialogue/...), the same signal Wynntils' DialogueModel uses:
 * hud/dialogue/text/control is the "press Shift" prompt, fonts containing /choice are options.
 */
public final class Dialogue {
	/** Vanilla keeps an action bar message for 3 seconds; Wynncraft resends dialogue while it is open. */
	private static final long TIMEOUT_MS = 3000;
	private static final String PREFIX = "hud/dialogue/", FADE = "hud/dialogue/effect/fade", CONTROL = "hud/dialogue/text/control";

	private static long lastSeen;
	private static Component message;
	private static boolean requiresShift, hasChoices;

	private Dialogue() {}

	public static boolean isActive() {
		return lastSeen != 0 && System.currentTimeMillis() - lastSeen < TIMEOUT_MS;
	}

	/** The action bar message that holds the dialogue, while one is active. */
	public static Component message() {
		return isActive() ? message : null;
	}

	/** Wynncraft shows its "Shift to continue" prompt: the text has finished typing. */
	public static boolean requiresShift() {
		return isActive() && requiresShift;
	}

	/** The dialogue offers options to pick from (picked with hotbar keys 1, 2, ...). */
	public static boolean hasChoices() {
		return isActive() && hasChoices;
	}

	/** Called for every action bar message. */
	public static void onActionBar(Component msg) {
		CharacterScreen.onActionBar(msg);
		boolean[] flags = new boolean[3]; // dialogue, control, choice
		if (msg != null) {
			msg.visit((Style style, String text) -> {
				String path = fontPath(style);
				if (path != null && path.startsWith(PREFIX) && !path.startsWith(FADE)) {
					flags[0] = true;
					if (path.equals(CONTROL)) flags[1] = true;
					if (path.contains("/choice")) flags[2] = true;
				}
				return Optional.empty();
			}/*? if >=26.4 {*//*, Boolean.FALSE*//*?}*/, Style.EMPTY);
		}
		if (!flags[0] && msg != null) {
			// Older plain-text prompt.
			String s = msg.getString();
			if (s.contains("to continue") && (s.contains("SHIFT") || s.contains("SNEAK"))) flags[0] = flags[1] = true;
		}
		if (flags[0]) {
			lastSeen = System.currentTimeMillis();
			message = msg;
			requiresShift = flags[1];
			hasChoices = flags[2];
		} else {
			reset();
		}
	}

	public static void reset() {
		lastSeen = 0;
		message = null;
		requiresShift = hasChoices = false;
	}

	/** The resource path of a style's custom font, or null for the default font. */
	public static String fontPath(Style style) {
		if (style == null) return null;
		//? if >=1.21.9 {
		if (style.getFont() instanceof FontDescription.Resource res) return res.id().getPath();
		return null;
		//?} else {
		/*return style.getFont() != null ? style.getFont().getPath() : null;
		*///?}
	}

	public static boolean isDialogueFont(String path) {
		return path != null && path.startsWith(PREFIX) && !path.startsWith(FADE);
	}

	public static boolean isChoiceFont(String path) {
		return isDialogueFont(path) && path.contains("/choice");
	}
}
