package dev.wynnmobile.wynn;

import dev.wynnmobile.Actions;
import dev.wynnmobile.config.WMConfig;
import dev.wynnmobile.control.Draw;
import dev.wynnmobile.control.TouchHud;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Tap the dialogue box to continue (one Shift tap, as on PC). With options on screen, tapping the
 * options moves Wynncraft's pointer to the next one (one scroll step, as on PC) and tapping the rest
 * of the box picks the pointed option (Shift). Replaces the old Next button. A drag that starts on
 * the box still turns the camera: only a still tap counts (TouchHud.tapHandlers).
 */
public final class DialogueTap {
	private static DialogueLayout.Rect flash;
	private static long flashAt;
	private static final long FLASH_MS = 220;

	private DialogueTap() {}

	public static boolean enabled() {
		return WMConfig.get().tapDialogue && Dialogue.isActive();
	}

	/** A still tap on the world. Returns true when it hit the dialogue. */
	public static boolean tap(float x, float y) {
		if (!enabled()) return false;
		DialogueLayout.Rect box = DialogueLayout.box();
		DialogueLayout.Rect options = Dialogue.hasChoices() ? optionsArea() : null;
		if (options != null && options.contains(x, y)) {
			// Next option: one wheel step, as Wynncraft's "scroll to choose option".
			Actions.scroll(-1);
			flash(options);
			Actions.haptic();
			return true;
		}
		if (box != null && box.grow(4).contains(x, y)) {
			TouchHud.sneakPulseTicks = 3; // one Shift tap: continue, or pick the pointed option
			flash(box);
			Actions.haptic();
			return true;
		}
		return false;
	}

	/** True for a point on the dialogue box or its options. */
	public static boolean covers(float x, float y) {
		if (!enabled()) return false;
		DialogueLayout.Rect box = DialogueLayout.box();
		DialogueLayout.Rect options = Dialogue.hasChoices() ? optionsArea() : null;
		return (box != null && box.grow(4).contains(x, y)) || (options != null && options.contains(x, y));
	}

	/** All the options as one area, or null when they were not found. */
	private static DialogueLayout.Rect optionsArea() {
		DialogueLayout.Rect area = null;
		for (DialogueLayout.Rect c : DialogueLayout.choices()) area = area == null ? c : area.union(c);
		return area == null ? null : area.grow(3);
	}

	private static void flash(DialogueLayout.Rect r) {
		flash = r;
		flashAt = System.currentTimeMillis();
	}

	/** Shows what can be tapped: a soft outline on the box or the options, and a hint chip. */
	public static void render(GuiGraphics g, float opacity) {
		if (!enabled()) return;
		DialogueLayout.Rect box = DialogueLayout.box();
		if (box == null) return;
		Font font = Minecraft.getInstance().font;
		long now = System.currentTimeMillis();
		float a = Math.max(0.35f, opacity);
		List<DialogueLayout.Rect> choices = Dialogue.hasChoices() ? DialogueLayout.choices() : List.of();
		if (!choices.isEmpty()) {
			for (DialogueLayout.Rect c : choices) glow(g, c.grow(2), 0xFFE082, a * 0.7f);
			chip(g, font, "Tap options: next \u00b7 Tap box: choose", box, a);
		} else if (Dialogue.requiresShift()) {
			// Breathing outline: the whole box is the Next button.
			float pulse = 0.55f + 0.45f * (float) Math.sin(now / 260.0);
			glow(g, box.grow(3), 0xFFE082, a * pulse);
			chip(g, font, "Tap to continue ›", box, a);
		}
		if (flash != null && now - flashAt < FLASH_MS) {
			float t = 1f - (now - flashAt) / (float) FLASH_MS;
			DialogueLayout.Rect f = flash.grow(2);
			g.fill((int) f.x0(), (int) f.y0(), (int) f.x1(), (int) f.y1(), Draw.alpha(0xFFE082, 0.35f * t));
		}
	}

	private static void glow(GuiGraphics g, DialogueLayout.Rect r, int rgb, float a) {
		int x = (int) r.x0(), y = (int) r.y0(), w = (int) Math.ceil(r.width()), h = (int) Math.ceil(r.height());
		Draw.outline(g, x, y, w, h, Draw.alpha(rgb, Math.min(1f, a)));
		Draw.outline(g, x - 1, y - 1, w + 2, h + 2, Draw.alpha(rgb, Math.min(1f, a) * 0.35f));
	}

	/** A small yellow label above the box's top-right corner, clear of Wynncraft's own text. */
	private static void chip(GuiGraphics g, Font font, String text, DialogueLayout.Rect box, float a) {
		int w = font.width(text) + 10, h = 12;
		int x = (int) Math.min(box.x1() - w, Minecraft.getInstance().getWindow().getGuiScaledWidth() - w - 4);
		int y = (int) Math.max(2, box.y0() - h - 3);
		g.fill(x, y, x + w, y + h, Draw.alpha(0xFFE082, Math.min(1f, a + 0.3f)));
		g.drawString(font, text, x + 5, y + 2, 0xFF2A2310, false);
	}
}
