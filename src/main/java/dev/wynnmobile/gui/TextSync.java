package dev.wynnmobile.gui;

import dev.wynnmobile.MC;
import dev.wynnmobile.WynnMobile;
import dev.wynnmobile.touch.ProxyClient;
import dev.wynnmobile.touch.TextState;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

/**
 * The phone keyboard for Minecraft's own text boxes (chat, anvil, search boxes, ...).
 *
 * Zalith and Amethyst both speak the TouchController "text_status" capability: the game tells the
 * launcher what the focused box holds, the launcher opens the phone keyboard on it, and every edit
 * comes back as the box's new text and cursor, which we put into the box. The keyboard's Enter
 * arrives as a normal Enter key. A launcher that only has "keyboard_show" just gets told to show
 * its keyboard, which then types as a hardware keyboard would.
 */
public final class TextSync {
	private TextSync() {}

	/** The screen the keyboard was asked for; it is only shown while that screen is open. */
	private static Screen wantedFor;
	/** What the launcher last knows the box holds (null: no text session open). */
	private static TextState lastSent;
	private static float[] lastArea;
	/** Close the launcher's session and open a new one, so a keyboard the player put away comes back. */
	private static boolean reopen;

	private static ProxyClient proxy() {
		return WynnMobile.isActive() ? WynnMobile.proxy() : null;
	}

	private static boolean textStatus(ProxyClient p) {
		return p != null && p.hasCapability("text_status");
	}

	/** Brings up the phone keyboard for the focused text box of this screen. */
	public static void show(Screen s) {
		ProxyClient p = proxy();
		if (p == null || s == null) return;
		wantedFor = s;
		reopen = true;
		// Signs have no text box to share: they get the launcher's plain keyboard where it has one.
		if (!textStatus(p) || focusedBox(s) == null) {
			plainKeyboard = true;
			p.showKeyboard(true);
		}
	}

	/** The launcher's plain keyboard ("keyboard_show") was asked for. */
	private static boolean plainKeyboard;

	/** Puts the keyboard away (the screen is closing). */
	public static void hide(Screen s) {
		if (wantedFor != s) return;
		wantedFor = null;
		ProxyClient p = proxy();
		if (p != null && plainKeyboard) p.showKeyboard(false);
		plainKeyboard = false;
	}

	/** A tap landed at this point: a text box there brings the keyboard up (again). */
	public static void tapped(Screen s, double x, double y) {
		if (s != null && boxAt(s, x, y) != null) show(s);
	}

	/** Each frame: keeps the launcher's text session in step with the focused text box. */
	public static void frame() {
		ProxyClient p = proxy();
		Screen s = MC.screen();
		if (!textStatus(p)) {
			if (p != null) p.textEdits().clear();
			lastSent = null;
			return;
		}
		if (wantedFor != null && wantedFor != s) wantedFor = null;
		EditBox box = wantedFor == null ? null : focusedBox(s);

		Optional<TextState> edit;
		while ((edit = p.textEdits().poll()) != null) {
			if (edit.isPresent() && box != null && lastSent != null) apply(box, edit.get());
		}

		if (box == null) {
			if (lastSent != null || lastArea != null) {
				p.sendInputStatus(null);
				p.sendInputArea(null);
			}
			lastSent = null;
			lastArea = null;
			reopen = false;
			return;
		}
		if (reopen && lastSent != null) {
			p.sendInputStatus(null);
			lastSent = null;
		}
		reopen = false;
		String text = box.getValue();
		int cursor = box.getCursorPosition();
		if (lastSent == null || !lastSent.text().equals(text) || lastSent.cursor() != cursor) {
			lastSent = TextState.at(text, cursor);
			p.sendInputStatus(lastSent);
		}
		var win = Minecraft.getInstance().getWindow();
		float w = win.getGuiScaledWidth(), h = win.getGuiScaledHeight();
		float[] area = {box.getX() / w, box.getY() / h, box.getWidth() / w, box.getHeight() / h};
		if (!Arrays.equals(area, lastArea)) {
			lastArea = area;
			p.sendInputArea(area);
		}
	}

	/** Puts the keyboard's edit into the box (the box's own length limit and filter still apply). */
	private static void apply(EditBox box, TextState edit) {
		if (!box.getValue().equals(edit.text())) box.setValue(edit.text());
		int len = box.getValue().length();
		box.setCursorPosition(Math.max(0, Math.min(len, edit.cursor())));
		box.setHighlightPos(Math.max(0, Math.min(len, edit.anchor())));
		// In step: remember the keyboard's own state (with its composing word). Otherwise (text too
		// long, characters the box refuses) the box's real contents are sent back on this frame.
		lastSent = box.getValue().equals(edit.text()) ? edit : TextState.at("\u0000", -1);
	}

	/** The text box that has the keyboard focus on this screen, if any can take typing now. */
	static EditBox focusedBox(Screen s) {
		if (s == null) return null;
		GuiEventListener f = s.getFocused();
		for (int i = 0; i < 8 && f instanceof ContainerEventHandler c && !(f instanceof EditBox); i++) f = c.getFocused();
		return f instanceof EditBox e && e.canConsumeInput() ? e : null;
	}

	/** The text box under a point, searching inside lists and panels. */
	static EditBox boxAt(ContainerEventHandler c, double x, double y) {
		for (GuiEventListener l : c.children()) {
			if (l instanceof EditBox e && e.isVisible() && e.isMouseOver(x, y)) return e;
			if (l instanceof ContainerEventHandler inner && l.isMouseOver(x, y)) {
				EditBox e = boxAt(inner, x, y);
				if (e != null) return e;
			}
		}
		return null;
	}
}
