package dev.wynnmobile.gui;

import dev.wynnmobile.MC;
import dev.wynnmobile.WynnMobile;
import dev.wynnmobile.control.Draw;
import dev.wynnmobile.gui.wynntils.ScreenInput;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;

/**
 * Touch for the chat screen, where the game HUD (and its buttons) is hidden:
 * <ul>
 *   <li>✕ in the top-right corner closes chat (on the finger's lift, like every ✕).</li>
 *   <li>⌨ next to it brings the phone keyboard back after it was put away; chat opens with it.</li>
 *   <li>Tapping the text line also brings the keyboard up; tapping links in chat still works.</li>
 *   <li>A tap away from the text line and the messages closes chat.</li>
 *   <li>Dragging over the messages scrolls them.</li>
 * </ul>
 */
public final class ChatTouch {
	private ChatTouch() {}

	private static final int SIZE = 20, GAP = 4;
	/** Movement (GUI px) before a touch counts as a drag instead of a tap. */
	private static final double SLOP = 6;

	private enum Mode { NONE, TAP, CLOSE, KEYBOARD, DRAG }

	private static Mode mode = Mode.NONE;
	private static Screen screen;
	/** The launcher's press can come before its cursor move: the spot is read on the next frame. */
	private static boolean pressPending;
	private static double downX, downY, lastY, scrollLeft;

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, s, width, height) -> {
			if (!(s instanceof ChatScreen) || !WynnMobile.isActive()) return;
			reset();
			TextSync.show(s);
			//? if >=26.4 {
			/*ScreenEvents.afterExtract(s).register((x, g) -> afterRender(g, s));
			*///?} else if >=26.1 {
			/*ScreenEvents.afterExtract(s).register((x, g, mx, my, delta) -> afterRender(g, s));
			*///?} else {
			ScreenEvents.afterRender(s).register((x, g, mx, my, delta) -> afterRender(g, s));
			//?}
			ScreenEvents.remove(s).register(x -> {
				TextSync.hide(x);
				if (screen == x) reset();
			});
		});
	}

	private static void reset() {
		mode = Mode.NONE;
		screen = null;
		pressPending = false;
	}

	public static boolean handles(Screen s) {
		return WynnMobile.isActive() && s instanceof ChatScreen;
	}

	/** The launcher's left button (each touch). Returns true when the screen must not get it as well. */
	public static boolean onButton(int action) {
		Screen s = MC.screen();
		if (action == 1) {
			screen = s;
			pressPending = true;
			mode = Mode.TAP;
			return true;
		}
		if (action != 0) return false;
		if (screen != s) {
			reset();
			return true;
		}
		if (pressPending) resolve(s);
		double x = ScreenInput.mouseX(), y = ScreenInput.mouseY();
		Mode m = mode;
		mode = Mode.NONE;
		switch (m) {
			case CLOSE -> { if (overClose(s, x, y)) s.onClose(); }
			case KEYBOARD -> { if (overKeyboard(s, x, y)) TextSync.show(s); }
			case TAP -> tap(s, downX, downY);
			default -> {}
		}
		return true;
	}

	/** Each frame, while a finger is down on chat. */
	public static void frame() {
		Screen s = MC.screen();
		if (screen == null || mode == Mode.NONE) return;
		if (s != screen) {
			reset();
			return;
		}
		if (pressPending) resolve(s);
		double y = ScreenInput.mouseY();
		if (mode == Mode.TAP && overMessages(s, downX, downY)
			&& (Math.abs(y - downY) > SLOP || Math.abs(ScreenInput.mouseX() - downX) > SLOP)) {
			mode = Mode.DRAG;
			lastY = y;
			scrollLeft = 0;
		}
		if (mode == Mode.DRAG) {
			// Finger down = older messages, like dragging a page. ChatScreen scrolls whole lines.
			scrollLeft += (y - lastY) / lineHeight();
			lastY = y;
			int lines = (int) scrollLeft;
			if (lines != 0) {
				lines = Math.max(-7, Math.min(7, lines));
				scrollLeft -= lines;
				// ChatScreen scrolls 7 lines per wheel step and drops the fraction of a step.
				ScreenInput.scroll(s, downX, downY, (lines + Math.signum(lines) * 0.05) / 7.0);
			}
		}
	}

	private static void resolve(Screen s) {
		pressPending = false;
		downX = ScreenInput.mouseX();
		downY = ScreenInput.mouseY();
		if (overClose(s, downX, downY)) mode = Mode.CLOSE;
		else if (overKeyboard(s, downX, downY)) mode = Mode.KEYBOARD;
		else mode = Mode.TAP;
	}

	private static void tap(Screen s, double x, double y) {
		s.mouseMoved(x, y);
		boolean used = ScreenInput.press(s, x, y, ScreenInput.LEFT, 0);
		ScreenInput.release(s, x, y, ScreenInput.LEFT, 0);
		if (MC.screen() != s) return; // a link opened something, or a command closed chat
		if (TextSync.boxAt(s, x, y) != null) TextSync.show(s);
		else if (!used && !overMessages(s, x, y)) s.onClose();
	}

	// ---- Layout ------------------------------------------------------------------------

	private static int closeX(Screen s) { return s.width - SIZE - GAP; }

	private static int keyboardX(Screen s) { return closeX(s) - SIZE - GAP; }

	private static boolean over(int bx, double x, double y) {
		return x >= bx - 3 && x < bx + SIZE + 3 && y >= GAP - 3 && y < GAP + SIZE + 3;
	}

	private static boolean overClose(Screen s, double x, double y) { return over(closeX(s), x, y); }

	private static boolean overKeyboard(Screen s, double x, double y) { return over(keyboardX(s), x, y); }

	private static double lineHeight() {
		var o = Minecraft.getInstance().options;
		return 9 * o.chatScale().get() * (1 + o.chatLineSpacing().get());
	}

	/** The open chat's message area, bottom-left above the text line. */
	private static boolean overMessages(Screen s, double x, double y) {
		var o = Minecraft.getInstance().options;
		double scale = o.chatScale().get();
		double w = ChatComponent.getWidth(o.chatWidth().get()) * scale + 12;
		double h = ChatComponent.getHeight(o.chatHeightFocused().get()) * scale + 6;
		double bottom = s.height - 14;
		return x <= w && y <= bottom && y >= bottom - 26 - h;
	}

	// ---- Drawing -----------------------------------------------------------------------

	private static void afterRender(GuiGraphics g, Screen s) {
		if (!WynnMobile.isActive() || MC.screen() != s) return;
		//? if >=1.21.6 {
		g.nextStratum();
		//?} else {
		/*Draw.push(g);
		Draw.translate3(g, 500);
		*///?}
		button(g, closeX(s), "✕", mode == Mode.CLOSE && screen == s);
		button(g, keyboardX(s), "⌨", mode == Mode.KEYBOARD && screen == s);
		//? if <1.21.6 {
		/*Draw.pop(g);
		*///?}
	}

	private static void button(GuiGraphics g, int x, String label, boolean pressed) {
		g.fill(x, GAP, x + SIZE, GAP + SIZE, pressed ? 0xE02A3A55 : 0xC0181C24);
		Draw.outline(g, x, GAP, SIZE, SIZE, 0x806FA8FF);
		Draw.label(g, label, x + SIZE / 2f, GAP + SIZE / 2f + 0.5f, 0xFFE6EBF2);
	}
}
