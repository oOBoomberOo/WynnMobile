package dev.wynnmobile.gui.wynntils;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * Modifier keys a touch gesture stands for. A phone has no Shift, Ctrl or Alt key, so while
 * WynnMobile sends a "Shift right-click" (from a hold menu) those keys read as held to code that
 * asks the keyboard directly, such as Wynntils' KeyboardUtils. Only during that one call.
 */
public final class VirtualKeys {
	private static int held;

	private VirtualKeys() {}

	static void hold(int mods) {
		held = mods;
	}

	/** Called by InputConstantsMixin: is this key held by a gesture? */
	public static boolean isDown(int key) {
		if (held == 0) return false;
		return switch (key) {
			case InputConstants.KEY_LSHIFT, InputConstants.KEY_RSHIFT -> (held & ScreenInput.SHIFT) != 0;
			case InputConstants.KEY_LCONTROL, InputConstants.KEY_RCONTROL -> (held & ScreenInput.CTRL) != 0;
			case InputConstants.KEY_LALT, InputConstants.KEY_RALT -> (held & ScreenInput.ALT) != 0;
			default -> false;
		};
	}
}
