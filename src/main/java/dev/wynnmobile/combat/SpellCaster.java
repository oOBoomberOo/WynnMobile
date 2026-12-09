package dev.wynnmobile.combat;

import dev.wynnmobile.Actions;
import dev.wynnmobile.config.WMConfig;

/**
 * Sends one Wynncraft spell combo (3 clicks) per button press, the way Wynncraft's rule 2 allows.
 * It never repeats on its own: holding a spell button does nothing extra, and at most one
 * further press is buffered while a combo is still being sent.
 */
public final class SpellCaster {
	/** true = right click, for the non-archer layout. Archers use the inverse. */
	private static final boolean[][] COMBOS = {
		{true, false, true},  // spell 1: R-L-R
		{true, true, true},   // spell 2: R-R-R (movement spell)
		{true, false, false}, // spell 3: R-L-L
		{true, true, false},  // spell 4: R-R-L
	};

	private static boolean[] current;
	private static int step;
	private static long nextClickAt;
	private static int buffered = -1;

	private SpellCaster() {}

	public static String comboLabel(int spell) {
		boolean archer = ClassDetector.isArcher();
		StringBuilder sb = new StringBuilder(3);
		for (boolean right : COMBOS[spell]) sb.append(right != archer ? 'R' : 'L');
		return sb.toString();
	}

	public static boolean isCasting() { return current != null; }

	/** Called on a spell button press. */
	public static void press(int spell) {
		if (spell < 0 || spell >= 4) return;
		if (current != null) {
			buffered = spell;
			return;
		}
		start(spell);
	}

	private static void start(int spell) {
		boolean archer = ClassDetector.isArcher();
		boolean[] combo = new boolean[3];
		for (int i = 0; i < 3; i++) combo[i] = COMBOS[spell][i] != archer;
		current = combo;
		step = 0;
		nextClickAt = 0;
		Actions.haptic();
		update();
	}

	/** Called every frame. */
	public static void update() {
		if (current == null) return;
		long now = System.currentTimeMillis();
		if (now < nextClickAt) return;
		boolean right = current[step];
		if (right) Actions.spellRightClick(); else Actions.spellLeftClick();
		WMConfig cfg = WMConfig.get();
		nextClickAt = now + (right ? cfg.rightClickDelayMs : cfg.leftClickDelayMs);
		step++;
		if (step >= current.length) {
			current = null;
			if (buffered >= 0) {
				int next = buffered;
				buffered = -1;
				// Respect the delay after the last click before the next press starts.
				pendingStart = next;
			}
		}
	}

	private static int pendingStart = -1;

	/** Called every frame after update() to start a buffered press once its delay passed. */
	public static void updateBuffered() {
		if (current == null && pendingStart >= 0 && System.currentTimeMillis() >= nextClickAt) {
			int s = pendingStart;
			pendingStart = -1;
			start(s);
		}
	}

	public static void cancel() {
		current = null;
		buffered = -1;
		pendingStart = -1;
	}
}
