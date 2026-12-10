package dev.wynnmobile.control;

import dev.wynnmobile.Actions;
import dev.wynnmobile.config.WMConfig;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Trackpad-style scrolling: two fingers put down together, close side by side, then dragged the
 * same way. Every finger-width of travel sends one mouse-wheel notch, so it feels like a wheel and
 * nothing keeps scrolling on its own. Built to never fire by accident in play:
 * <ul>
 *   <li>both fingers must land within 150 ms of each other, so joystick + aim never qualifies;</li>
 *   <li>they must start less than about 2.5 cm apart (two thumbs on separate buttons don't);</li>
 *   <li>neither may start on a button, the joystick or the hotbar (the caller decides);</li>
 *   <li>they must move the same way, keeping their spacing (a pinch or spread cancels it);</li>
 *   <li>a third finger cancels it.</li>
 * </ul>
 * Coordinates are GUI pixels. Fed with raw touches, separately from whatever else uses them.
 */
public final class TwoFingerScroll {
	private static final long TOGETHER_MS = 150;

	private static final class Finger {
		final float sx, sy;
		final long downAt = System.currentTimeMillis();
		final boolean free;
		float x, y;

		Finger(float x, float y, boolean free) {
			this.sx = this.x = x;
			this.sy = this.y = y;
			this.free = free;
		}
	}

	private enum State { IDLE, CANDIDATE, ACTIVE, DEAD }

	private static final Map<Integer, Finger> fingers = new LinkedHashMap<>();
	private static State state = State.IDLE;
	private static float lastMidY, travel;
	/** Fingers that took part in a scroll: their own tap/drag must do nothing when they lift. */
	private static final Set<Integer> used = new HashSet<>();

	private TwoFingerScroll() {}

	/** What a finger landed on: can it start a scroll there? */
	public interface FreeTest {
		boolean free(float x, float y);
	}

	/** Runs when a scroll is recognised, before the first notch (e.g. cancel a pending tap). */
	public interface StartHook {
		void start();
	}

	private static float unit(float w, float h) {
		return Math.min(w, h) / 9f; // the layout unit at 100% button size, ~0.8 cm on a phone
	}

	/** A finger went down or moved. Returns true while this finger is part of a scroll. */
	public static boolean move(int id, float x, float y, float w, float h, FreeTest freeTest, StartHook onStart) {
		Finger f = fingers.get(id);
		if (f == null) {
			f = new Finger(x, y, freeTest.free(x, y));
			fingers.put(id, f);
			down(w, h);
			return state == State.ACTIVE;
		}
		f.x = x;
		f.y = y;
		if (state == State.CANDIDATE) check(w, h, onStart);
		if (state == State.ACTIVE) scroll(w, h);
		return state == State.ACTIVE;
	}

	private static void down(float w, float h) {
		if (!WMConfig.get().twoFingerScroll) {
			state = State.DEAD;
			return;
		}
		if (fingers.size() == 1) {
			state = State.IDLE;
			return;
		}
		if (fingers.size() > 2 || state != State.IDLE) {
			state = State.DEAD; // a third finger, or a second pair: not a scroll
			return;
		}
		Finger[] p = pair();
		float u = unit(w, h);
		boolean together = Math.abs(p[0].downAt - p[1].downAt) <= TOGETHER_MS;
		boolean close = Math.hypot(p[0].sx - p[1].sx, p[0].sy - p[1].sy) <= 3.2f * u;
		state = together && close && p[0].free && p[1].free ? State.CANDIDATE : State.DEAD;
	}

	private static void check(float w, float h, StartHook onStart) {
		Finger[] p = pair();
		float u = unit(w, h);
		float d0x = p[0].x - p[0].sx, d0y = p[0].y - p[0].sy, d1x = p[1].x - p[1].sx, d1y = p[1].y - p[1].sy;
		float m0 = (float) Math.hypot(d0x, d0y), m1 = (float) Math.hypot(d1x, d1y);
		float spacing0 = (float) Math.hypot(p[0].sx - p[1].sx, p[0].sy - p[1].sy);
		float spacing = (float) Math.hypot(p[0].x - p[1].x, p[0].y - p[1].y);
		if (Math.abs(spacing - spacing0) > 0.9f * u) {
			state = State.DEAD; // pinch or spread
			return;
		}
		float slop = 0.3f * u;
		if (m0 < slop || m1 < slop) return; // not moving yet
		boolean sameWay = (d0x * d1x + d0y * d1y) / (m0 * m1) > 0.8f;
		boolean vertical = Math.abs(d0y + d1y) > Math.abs(d0x + d1x);
		if (!sameWay || !vertical) {
			state = State.DEAD;
			return;
		}
		state = State.ACTIVE;
		used.addAll(fingers.keySet());
		lastMidY = (p[0].y + p[1].y) / 2;
		travel = 0;
		onStart.start();
	}

	private static void scroll(float w, float h) {
		Finger[] p = pair();
		float mid = (p[0].y + p[1].y) / 2;
		travel += mid - lastMidY;
		lastMidY = mid;
		float step = 0.9f * unit(w, h);
		// Fingers down = content follows them down = wheel up (+1), like a trackpad.
		while (travel >= step) {
			travel -= step;
			Actions.scroll(1);
		}
		while (travel <= -step) {
			travel += step;
			Actions.scroll(-1);
		}
	}

	/** A finger lifted. Returns true if it took part in a scroll (its own gesture must be dropped). */
	public static boolean up(int id) {
		fingers.remove(id);
		if (fingers.isEmpty()) state = State.IDLE;
		else if (state == State.ACTIVE || state == State.CANDIDATE) state = State.DEAD;
		return used.remove(id);
	}

	public static void clear() {
		fingers.clear();
		used.clear();
		state = State.IDLE;
	}

	public static boolean wasUsed(int id) {
		return used.contains(id);
	}

	public static boolean isScrolling() {
		return state == State.ACTIVE;
	}

	private static Finger[] pair() {
		return fingers.values().toArray(new Finger[0]);
	}
}
