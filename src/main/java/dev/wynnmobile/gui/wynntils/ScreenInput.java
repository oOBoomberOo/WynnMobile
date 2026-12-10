package dev.wynnmobile.gui.wynntils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Sends mouse input straight to a screen, whatever form this Minecraft version takes it in.
 * Modifier keys (Shift, Ctrl, Alt) are passed in the event and also reported as held to anything
 * that asks the keyboard directly (see VirtualKeys), for the length of the call.
 */
public final class ScreenInput {
	public static final int LEFT = 0, RIGHT = 1, MIDDLE = 2;
	/** GLFW modifier bits. */
	public static final int SHIFT = 1, CTRL = 2, ALT = 4;

	private ScreenInput() {}

	/** A full click (press then release) at a point. */
	public static void click(Screen s, double x, double y, int button, int mods) {
		VirtualKeys.hold(mods);
		try {
			s.mouseMoved(x, y);
			press(s, x, y, button, mods);
			release(s, x, y, button, mods);
		} finally {
			VirtualKeys.hold(0);
		}
	}

	public static boolean press(Screen s, double x, double y, int button, int mods) {
		//? if >=1.21.9 {
		return s.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(button, mods)), false);
		//?} else {
		/*return s.mouseClicked(x, y, button);
		*///?}
	}

	public static boolean release(Screen s, double x, double y, int button, int mods) {
		//? if >=1.21.9 {
		return s.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(button, mods)));
		//?} else {
		/*return s.mouseReleased(x, y, button);
		*///?}
	}

	public static boolean drag(Screen s, double x, double y, int button, double dx, double dy) {
		//? if >=1.21.9 {
		return s.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(button, 0)), dx, dy);
		//?} else {
		/*return s.mouseDragged(x, y, button, dx, dy);
		*///?}
	}

	public static boolean scroll(Screen s, double x, double y, double amount) {
		return s.mouseScrolled(x, y, 0, amount);
	}

	/** The cursor in GUI coordinates (where the launcher put the finger). */
	public static double mouseX() {
		var mc = Minecraft.getInstance();
		//? if >=26.4 {
		/*return mc.mouseHandler.getScaledXPos(mc.getWindow());
		*///?} else {
		return mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth();
		//?}
	}

	public static double mouseY() {
		var mc = Minecraft.getInstance();
		//? if >=26.4 {
		/*return mc.mouseHandler.getScaledYPos(mc.getWindow());
		*///?} else {
		return mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight();
		//?}
	}
}
