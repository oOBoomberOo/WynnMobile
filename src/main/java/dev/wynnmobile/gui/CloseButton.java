package dev.wynnmobile.gui;

import dev.wynnmobile.control.Draw;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

/**
 * The touch ✕ that closes a menu. It sits just above the menu's top-right corner, and above
 * anything another mod or the server's texture puts on top of the menu (Wynntils' search bar,
 * loadout button and profession bar, Wynncraft's tall backgrounds, creative tabs). Where there is
 * no room above, it goes beside the menu, and on full-screen screens in the screen's corner.
 *
 * <p>It is placed again every frame (mods add widgets after init), except while a finger is down,
 * so it never slides away from a finger that is on it (or follows a carried item).
 */
public final class CloseButton {
	public static final int SIZE = 18;
	/** Space between the ✕ and what it sits on. */
	private static final int GAP = 3;
	/** The tap area reaches this far past the drawn square. */
	private static final int PAD = 4;

	private static Screen placedFor;
	private static int x, y;

	private CloseButton() {}

	/** What was already drawn when the screen began drawing (the HUD under it), to leave out. */
	private static final java.util.Set<Long> before = new java.util.HashSet<>();

	/** Call once a screen is set up: notes the HUD drawn under it each frame, which never counts. */
	public static void watch(Screen screen) {
		//? if >=26.4 {
		/*net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.beforeExtract(screen).register((s, g) -> snapshot(g));
		*///?} else if >=26.1 {
		/*net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.beforeExtract(screen).register((s, g, mx, my, delta) -> snapshot(g));
		*///?} else {
		net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.beforeRender(screen).register((s, g, mx, my, delta) -> snapshot(g));
		//?}
	}

	private static void snapshot(GuiGraphics g) {
		before.clear();
		List<int[]> boxes = new ArrayList<>();
		drawn(g, boxes);
		for (int[] b : boxes) before.add(key(b));
	}

	private static long key(int[] b) {
		return ((long) (b[0] & 0xFFFF) << 48) | ((long) (b[1] & 0xFFFF) << 32) | ((long) (b[2] & 0xFFFF) << 16) | (b[3] & 0xFFFF);
	}

	/** The menu's box in GUI pixels, or null for a screen with no menu box (corner placement). */
	public record Menu(int left, int top, int right, int bottom) {}

	/**
	 * Places the ✕ for this frame. Call before drawing anything of ours, so only the screen's own
	 * drawing counts as "on top of the menu". {@code g} may be null (no drawing seen yet).
	 */
	public static void place(GuiGraphics g, Screen s, Menu menu, boolean fingerDown) {
		if (placedFor == s && fingerDown) return;
		placedFor = s;
		if (menu == null) {
			corner(s);
			return;
		}
		List<int[]> boxes = new ArrayList<>();
		widgets(s, boxes);
		if (g != null) {
			List<int[]> drawn = new ArrayList<>();
			drawn(g, drawn);
			for (int[] b : drawn) if (!before.contains(key(b))) boxes.add(b);
		}
		boxes.removeIf(b -> b[2] - b[0] >= s.width - 4); // full-screen backdrops

		// Climb over everything stacked on the menu's top edge.
		int top = menu.top();
		boolean moved = true;
		while (moved) {
			moved = false;
			for (int[] b : boxes) {
				if (b[2] <= menu.left() || b[0] >= menu.right()) continue;
				if (b[1] < top && b[3] >= top - GAP) {
					top = b[1];
					moved = true;
				}
			}
		}

		int bx = menu.right() - SIZE, by = top - GAP - SIZE;
		if (by >= 2) {
			x = clamp(bx, 2, s.width - SIZE - 2);
			y = by;
			return;
		}
		// No room above: beside the menu's top corner, right side first.
		int ty = Math.max(2, Math.min(menu.top(), s.height - SIZE - 2));
		int[] sides = {menu.right() + GAP + 1, menu.left() - GAP - 1 - SIZE};
		for (int sx : sides) {
			if (sx >= 2 && sx + SIZE <= s.width - 2 && free(boxes, sx - 1, ty - 1, sx + SIZE + 1, ty + SIZE + 1)) {
				x = sx;
				y = ty;
				return;
			}
		}
		corner(s);
	}

	/** Old placement for screens without a menu box: the top-right corner, or another free corner. */
	private static void corner(Screen s) {
		int[][] spots = {{s.width - SIZE - 4, 4}, {s.width - SIZE - 4, s.height - SIZE - 14}, {4, 4}};
		for (int[] p : spots) {
			if (freeChildren(s, p[0] - 2, p[1] - 2, SIZE + 4, SIZE + 4)) {
				x = p[0];
				y = p[1];
				return;
			}
		}
		x = spots[0][0];
		y = spots[0][1];
	}

	public static boolean placed(Screen s) {
		return placedFor == s;
	}

	public static boolean hit(Screen s, double px, double py) {
		if (placedFor != s) return false;
		return px >= x - PAD && px < x + SIZE + PAD && py >= y - PAD && py < y + SIZE + PAD;
	}

	public static void draw(GuiGraphics g, Screen s) {
		if (placedFor != s) return;
		g.fill(x, y, x + SIZE, y + SIZE, 0xC0181C24);
		Draw.outline(g, x, y, SIZE, SIZE, 0x806FA8FF);
		Draw.label(g, "✕", x + SIZE / 2f, y + SIZE / 2f + 0.5f, 0xFFE6EBF2);
	}

	public static void forget(Screen s) {
		if (placedFor == s) placedFor = null;
	}

	// ---- What is on screen ---------------------------------------------------------------

	private static void widgets(Screen s, List<int[]> out) {
		for (GuiEventListener c : s.children()) {
			if (c instanceof AbstractWidget w && visible(w) && w.getWidth() > 0 && w.getHeight() > 0) {
				out.add(new int[] {w.getX(), w.getY(), w.getX() + w.getWidth(), w.getY() + w.getHeight()});
			}
		}
	}

	/** Everything the screen drew this frame (textures, fills, text), from the GUI render state. */
	private static void drawn(GuiGraphics g, List<int[]> out) {
		//? if >=1.21.6 {
		var state = ((dev.wynnmobile.mixin.GuiGraphicsAccessor) g).wynnmobile$renderState();
		//? if >=26.1 {
		/*state.forEachElement(e -> add(e.bounds(), out), net.minecraft.client.renderer.state.gui.GuiRenderState.TraverseRange.ALL);
		*///?} else if >=1.21.9 {
		state.forEachElement(e -> add(e.bounds(), out), net.minecraft.client.gui.render.state.GuiRenderState.TraverseRange.ALL);
		//?} else {
		/*state.forEachElement((e, layer) -> add(e.bounds(), out), net.minecraft.client.gui.render.state.GuiRenderState.TraverseRange.ALL);
		*///?}
		state.forEachText(t -> add(t.bounds(), out));
		//?}
	}

	//? if >=1.21.6 {
	private static void add(net.minecraft.client.gui.navigation.ScreenRectangle r, List<int[]> out) {
		if (r == null || r.width() <= 0 || r.height() <= 0) return;
		out.add(new int[] {r.left(), r.top(), r.right(), r.bottom()});
	}
	//?}

	private static boolean free(List<int[]> boxes, int x0, int y0, int x1, int y1) {
		for (int[] b : boxes) if (b[0] < x1 && b[2] > x0 && b[1] < y1 && b[3] > y0) return false;
		return true;
	}

	private static boolean freeChildren(Screen s, int x, int y, int w, int h) {
		for (int i = 0; i <= 2; i++) for (int j = 0; j <= 2; j++) {
			if (s.getChildAt(x + w * i / 2.0, y + h * j / 2.0).isPresent()) return false;
		}
		return true;
	}

	private static boolean visible(AbstractWidget w) {
		//? if >=26.4 {
		/*return w.isVisible();
		*///?} else {
		return w.visible;
		//?}
	}

	private static int clamp(int v, int lo, int hi) {
		return Math.max(lo, Math.min(hi, v));
	}
}
