package dev.wynnmobile.gui;

import dev.wynnmobile.Actions;
import dev.wynnmobile.control.Draw;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Floating quick-action bubbles anchored to something on screen (an item slot, a map marker):
 * a row of labelled pills just above the anchor, with a small tail pointing at it, or below it
 * when there is no room above. A tap on a pill runs its action once; the owner dismisses the
 * bubbles on any other tap. Reusable by any screen: build, then call render() each frame and
 * tap() on touch-down.
 */
public final class QuickActions {
	/** One bubble. accent is the border and icon colour (RGB), fill the background (RGB). */
	public record Action(String label, int accent, int fill, Runnable run) {}

	public static final int GREEN = 0x9CE29C, GREEN_FILL = 0x1E3A24, GOLD = 0xFFD54F, GOLD_FILL = 0x3A3218;

	private static final int H = 18, PAD = 8, GAP = 5, TAIL = 4;

	private final List<Action> actions;
	private final float ax0, ay0, ax1, ay1;
	private final long shownAt = System.currentTimeMillis();
	private int[][] rects; // x0, y0, x1, y1 per action
	private boolean below;
	private int tailX;

	/** Anchor box in GUI pixels (e.g. the slot the item is in). */
	public QuickActions(List<Action> actions, float ax0, float ay0, float ax1, float ay1) {
		this.actions = actions;
		this.ax0 = ax0;
		this.ay0 = ay0;
		this.ax1 = ax1;
		this.ay1 = ay1;
	}

	private void layout(Font font, int screenW, int screenH) {
		rects = new int[actions.size()][];
		int total = -GAP;
		int[] widths = new int[actions.size()];
		for (int i = 0; i < actions.size(); i++) {
			widths[i] = Math.max(34, font.width(actions.get(i).label()) + PAD * 2);
			total += widths[i] + GAP;
		}
		float cx = (ax0 + ax1) / 2;
		int x = Math.round(Math.max(4, Math.min(screenW - 4 - total, cx - total / 2f)));
		int y = Math.round(ay0 - TAIL - 2 - H);
		below = y < 4;
		if (below) y = Math.round(Math.min(screenH - H - 4, ay1 + TAIL + 2));
		for (int i = 0; i < actions.size(); i++) {
			rects[i] = new int[] {x, y, x + widths[i], y + H};
			x += widths[i] + GAP;
		}
		tailX = Math.round(cx);
	}

	/** Index of the bubble under a point, or -1. Bubbles are generous: 3 px of slack all round. */
	public int hit(double x, double y) {
		if (rects == null) return -1;
		for (int i = 0; i < rects.length; i++) {
			int[] r = rects[i];
			if (x >= r[0] - 3 && x < r[2] + 3 && y >= r[1] - 3 && y < r[3] + 3) return i;
		}
		return -1;
	}

	/** Runs the bubble under the point once. Returns false (and does nothing) when none is there. */
	public boolean tap(double x, double y) {
		int i = hit(x, y);
		if (i < 0) return false;
		Actions.haptic();
		actions.get(i).run().run();
		return true;
	}

	public void render(GuiGraphics g, int screenW, int screenH) {
		Font font = Minecraft.getInstance().font;
		layout(font, screenW, screenH);
		float t = Math.min(1f, (System.currentTimeMillis() - shownAt) / 140f);
		float ease = 1f - (1f - t) * (1f - t);
		int lift = Math.round((1f - ease) * 4) * (below ? -1 : 1);
		for (int i = 0; i < actions.size(); i++) {
			Action a = actions.get(i);
			int[] r = rects[i];
			int x0 = r[0], y0 = r[1] + lift, x1 = r[2], y1 = r[3] + lift;
			int fill = Draw.alpha(a.fill(), 0.95f * ease), border = Draw.alpha(a.accent(), ease);
			// Pill: rounded by trimming the corner pixels, a drop shadow, a 1 px accent border.
			g.fill(x0 + 1, y1, x1 + 1, y1 + 2, Draw.alpha(0x000000, 0.35f * ease));
			g.fill(x0 + 2, y0, x1 - 2, y1, border);
			g.fill(x0, y0 + 2, x1, y1 - 2, border);
			g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, border);
			g.fill(x0 + 2, y0 + 1, x1 - 2, y1 - 1, fill);
			g.fill(x0 + 1, y0 + 2, x1 - 1, y1 - 2, fill);
			int tw = font.width(a.label());
			g.drawString(font, a.label(), (x0 + x1 - tw) / 2, y0 + (H - 8) / 2, Draw.alpha(0xFFFFFF, ease), false);
		}
		// Tail pointing at the anchor, under the bubble nearest to it.
		int[] near = rects[0];
		for (int[] r : rects) if (Math.abs((r[0] + r[2]) / 2 - tailX) < Math.abs((near[0] + near[2]) / 2 - tailX)) near = r;
		int tx = Math.max(near[0] + 4, Math.min(near[2] - 4, tailX));
		int col = Draw.alpha(actions.get(java.util.Arrays.asList(rects).indexOf(near)).accent(), ease);
		for (int k = 0; k < TAIL; k++) {
			int y = below ? near[1] + lift - 1 - k : near[3] + lift + k;
			g.fill(tx - (TAIL - k), y, tx + (TAIL - k), y + 1, col);
		}
	}
}
