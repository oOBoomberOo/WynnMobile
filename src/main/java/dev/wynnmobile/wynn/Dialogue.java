package dev.wynnmobile.wynn;

import java.util.Optional;
import net.minecraft.network.chat.Component;
//? if >=1.21.9 {
import net.minecraft.network.chat.FontDescription;
//?}
import net.minecraft.network.chat.Style;

/**
 * Knows whether a Wynncraft NPC dialogue is on screen. Wynncraft draws dialogue in the action bar
 * with its own fonts (hud/dialogue/...), the same signal Wynntils' DialogueModel uses.
 */
public final class Dialogue {
	/** Vanilla keeps an action bar message for 3 seconds; Wynncraft resends dialogue while it is open. */
	private static final long TIMEOUT_MS = 3000;
	private static long lastSeen;

	private Dialogue() {}

	public static boolean isActive() {
		return lastSeen != 0 && System.currentTimeMillis() - lastSeen < TIMEOUT_MS;
	}

	/** Called for every action bar message. */
	public static void onActionBar(Component message) {
		if (isDialogue(message)) lastSeen = System.currentTimeMillis();
		else lastSeen = 0;
	}

	public static void reset() {
		lastSeen = 0;
	}

	static boolean isDialogue(Component message) {
		if (message == null) return false;
		Optional<Boolean> found = message.visit((Style style, String text) -> {
			//? if >=1.21.9 {
			if (style.getFont() instanceof FontDescription.Resource res) {
				String path = res.id().getPath();
			//?} else {
			/*if (style.getFont() != null) {
				String path = style.getFont().getPath();
			*///?}
				if (path.startsWith("hud/dialogue/") && !path.startsWith("hud/dialogue/effect/fade")) return Optional.of(Boolean.TRUE);
			}
			return Optional.empty();
		}/*? if >=26.4 {*//*, Boolean.FALSE*//*?}*/, Style.EMPTY);
		if (found.orElse(false)) return true;
		// Older plain-text prompt.
		String s = message.getString();
		return s.contains("to continue") && (s.contains("SHIFT") || s.contains("SNEAK"));
	}
}
