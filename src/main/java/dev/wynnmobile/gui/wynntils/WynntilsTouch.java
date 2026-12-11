package dev.wynnmobile.gui.wynntils;

import dev.wynnmobile.Actions;
import dev.wynnmobile.MC;
import dev.wynnmobile.WynnMobile;
import dev.wynnmobile.config.WMConfig;
import dev.wynnmobile.control.Draw;
import dev.wynnmobile.touch.TouchEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/**
 * Touch gestures for Wynntils' own screens (map, guides, content book, settings, lootruns, item
 * filter, overlays...). The same language as the inventory:
 *
 * <ul>
 *   <li>Tap: what a click does there.</li>
 *   <li>Hold: a menu of the other things you can do with it (right, middle and Shift clicks), named
 *       after the hints in its tooltip when it has them ("View on map", "Open on the wiki").</li>
 *   <li>Drag: scroll the list under the finger, with momentum. On book screens a swipe turns one
 *       page. On maps a drag pans, two fingers pinch to zoom, and a double tap zooms in.</li>
 *   <li>The ✕ in the corner closes the screen; tapping a text box brings up the phone keyboard.</li>
 * </ul>
 *
 * The launcher turns each touch into a left click. Those clicks are held back until the gesture is
 * known, then the screen gets only the input that gesture stands for: one click per tap, nothing
 * repeats on its own. Everything works without real multi-touch except pinching.
 */
public final class WynntilsTouch {
	private static final double SLOP = 6;
	private static final long DOUBLE_MS = 260;
	/** Finger travel per mouse-wheel step; Wynntils scrolls 10 GUI pixels per step. */
	private static final double NOTCH = 10;
	private static final double SWIPE = 36;
	/** Finger travel per block on stepped grids (the content book moves 18 activities a step). */
	private static final double STEP = 44;
	private static int steps;

	private enum State { IDLE, PENDING, CLOSE, NATIVE, SCROLL, STEP, SWIPE, PAN, HOLD_MENU, PINCH, SWALLOW }

	private static Screen screen;
	private static Wynntils.Mode mode = Wynntils.Mode.SCROLL;
	private static State state = State.IDLE;
	private static double downX, downY, lastX, lastY;
	private static long downAt;
	private static boolean swiped;
	private static double scrollAcc;
	/** Recent finger samples (time, x, y), for the fling speed. */
	private static final ArrayDeque<double[]> samples = new ArrayDeque<>();
	private static double flingVX, flingVY;
	private static long lastFrame;

	private static ActionSheet sheet;
	private static int sheetPressed = -1;

	/** A map tap waits briefly in case it is the first of a double tap (zoom in). */
	private static boolean tapWaiting;
	private static double waitX, waitY;
	private static long waitAt;
	private static ZoomAnim zoomAnim;

	private record ZoomAnim(float from, float to, double ax, double ay, double wx, double wz, long start) {}

	/** Fingers from the launcher's multi-touch channel (GUI coordinates), for pinching. */
	private static final Map<Integer, double[]> fingers = new HashMap<>();
	private static double pinchD0, pinchWX, pinchWZ;
	private static float pinchScale0;

	private WynntilsTouch() {}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, s, width, height) -> {
			if (!WynnMobile.isActive() || !Wynntils.isScreen(s)) return;
			if (s != screen) reset();
			screen = s;
			dev.wynnmobile.gui.CloseButton.forget(s); // widgets may have moved
			dev.wynnmobile.gui.CloseButton.watch(s);
			TooltipCapture.enabled = true;
			//? if >=26.4 {
			/*ScreenEvents.afterExtract(s).register((x, g) -> afterRender(g, s));
			*///?} else if >=26.1 {
			/*ScreenEvents.afterExtract(s).register((x, g, mx, my, delta) -> afterRender(g, s));
			*///?} else {
			ScreenEvents.afterRender(s).register((x, g, mx, my, delta) -> afterRender(g, s));
			//?}
			ScreenEvents.remove(s).register(x -> {
				if (screen == x) {
					reset();
					screen = null;
				}
				Wynntils.keyboard(false);
			});
		});
	}

	private static void reset() {
		state = State.IDLE;
		pressPending = false;
		mouseDown = false;
		sheet = null;
		tapWaiting = false;
		zoomAnim = null;
		flingVX = flingVY = 0;
		samples.clear();
		TooltipCapture.enabled = false;
	}

	/** A hold menu is open: hover tooltips would cover it. */
	public static boolean hidesTooltips() {
		return sheet != null && screen != null;
	}

	/** True while touch gestures run this screen's input. */
	public static boolean handles(Screen s) {
		return WynnMobile.isActive() && s != null && s == screen;
	}

	// ---- Input from the launcher -------------------------------------------------------

	/**
	 * The launcher's left button (each touch). Returns true when the touch is ours, so the screen
	 * does not also get it as a click.
	 */
	public static boolean onButton(int action) {
		Screen s = screen;
		if (s == null) return false;
		if (action == 1) {
			// The launcher's press can arrive before its cursor move, with the cursor still where the
			// last touch ended: the spot is read on the next frame, from the finger itself.
			pressPending = true;
			mouseDown = true;
		} else if (action == 0) {
			resolvePress(s);
			double[] p = fingerPos();
			release(s, p[0], p[1]);
			mouseDown = false;
			mouseUpAt = System.nanoTime();
			// One finger lifted with nothing else down: no finger can be left. A lost "up" from the
			// launcher must not leave a ghost finger that turns every later touch into a pinch.
			if (state != State.PINCH && fingers.size() <= 1) fingers.clear();
		}
		return true;
	}

	/** A press whose position is not known yet (see onButton). */
	private static boolean pressPending;
	/** The launcher's button is down (a touch is on the screen), and when it last went up (nanoTime). */
	private static boolean mouseDown;
	private static long mouseUpAt;

	private static void resolvePress(Screen s) {
		if (!pressPending) return;
		pressPending = false;
		double[] p = fingerPos();
		press(s, p[0], p[1]);
	}

	/**
	 * Where the finger is, in GUI coordinates: the launcher's touch channel when one finger is down
	 * (exact), else the cursor it moves.
	 */
	private static double[] fingerPos() {
		if (fingers.size() == 1) {
			double[] f = fingers.values().iterator().next();
			return new double[] {f[0], f[1]};
		}
		return new double[] {ScreenInput.mouseX(), ScreenInput.mouseY()};
	}

	/** Drop the launcher's own scroll (made from two fingers) while fingers pinch. */
	public static boolean blockScroll() {
		return screen != null && (state == State.PINCH || fingers.size() >= 2);
	}

	/** A finger from the multi-touch channel while a screen is open. */
	public static void proxyEvent(TouchEvent e, float w, float h) {
		if (screen == null) {
			fingers.clear();
			return;
		}
		switch (e.type()) {
			case DOWN_OR_MOVE -> {
				boolean added = !fingers.containsKey(e.id());
				// A new finger while no touch is down: fingers not heard from since the last lift are
				// ghosts (their "up" was lost), not part of this gesture.
				if (added && !mouseDown) fingers.values().removeIf(f -> f[2] < mouseUpAt);
				fingers.put(e.id(), new double[] {e.x() * w, e.y() * h, System.nanoTime()});
				if (added && fingers.size() == 2) startPinch(screen);
			}
			case UP -> {
				fingers.remove(e.id());
				if (fingers.size() < 2 && state == State.PINCH) state = State.SWALLOW;
			}
			case CLEAR -> {
				fingers.clear();
				if (state == State.PINCH) state = State.SWALLOW;
			}
		}
	}

	private static void press(Screen s, double x, double y) {
		flingVX = flingVY = 0;
		zoomAnim = null;
		// The press is read a frame late, so a second finger may already have started a pinch.
		if (state == State.PINCH) return;
		if (fingers.size() >= 2) {
			startPinch(s);
			return;
		}
		if (sheet != null) {
			int i = sheet.itemAt(x, y);
			if (i < 0) {
				sheet = null; // a tap elsewhere just closes the menu
				state = State.SWALLOW;
			} else {
				sheetPressed = i;
				sheet.setPressed(i);
				state = State.HOLD_MENU;
			}
			return;
		}
		if (onClose(s, x, y)) {
			// Closes when the finger lifts on it (release), so nothing of this touch is left for the
			// game behind the screen.
			state = State.CLOSE;
			return;
		}
		mode = Wynntils.mode(s);
		if (mode == Wynntils.Mode.MAP && tapWaiting && System.currentTimeMillis() - waitAt < DOUBLE_MS
			&& Math.hypot(x - waitX, y - waitY) < 24) {
			tapWaiting = false;
			doubleTapZoom(s, x, y);
			state = State.SWALLOW;
			return;
		}
		state = State.PENDING;
		downX = lastX = x;
		downY = lastY = y;
		downAt = System.currentTimeMillis();
		swiped = false;
		scrollAcc = 0;
		samples.clear();
		sample(x, y);
	}

	private static void release(Screen s, double x, double y) {
		switch (state) {
			case CLOSE -> {
				state = State.IDLE;
				if (onClose(s, x, y)) {
					Wynntils.keyboard(false);
					s.onClose();
				}
			}
			case PENDING -> {
				state = State.IDLE;
				if (mode == Wynntils.Mode.MAP && !overWidget(s, downX, downY)) {
					// Wait in case a second tap follows (double tap zooms in).
					tapWaiting = true;
					waitX = downX;
					waitY = downY;
					waitAt = System.currentTimeMillis();
				} else {
					tap(s, downX, downY);
				}
			}
			case NATIVE -> {
				state = State.IDLE;
				ScreenInput.release(s, x, y, ScreenInput.LEFT, 0);
			}
			case SCROLL, PAN -> {
				double[] v = velocity();
				flingVX = mode == Wynntils.Mode.MAP ? v[0] : 0;
				flingVY = v[1];
				state = State.IDLE;
			}
			case STEP -> {
				double vy = velocity()[1];
				if (steps == 0 && (Math.abs(y - downY) > STEP / 2 || Math.abs(vy) > 300)) step(s, y - downY < 0);
				state = State.IDLE;
			}
			case SWIPE -> {
				if (!swiped) {
					double dx = x - downX, dy = y - downY;
					double[] v = velocity();
					boolean horizontal = Math.abs(dx) >= Math.abs(dy);
					double d = horizontal ? dx : dy, vel = horizontal ? v[0] : v[1];
					if (Math.abs(d) > SWIPE / 2 || Math.abs(vel) > 300) turnPage(s, d < 0);
				}
				state = State.IDLE;
			}
			case HOLD_MENU -> {
				state = State.IDLE;
				if (sheet != null && sheetPressed >= 0) {
					int i = sheet.itemAt(x, y);
					ActionSheet open = sheet;
					sheet.setPressed(-1);
					if (i == sheetPressed) {
						sheet = null;
						open.items.get(i).run().run();
						Actions.haptic();
					}
				}
				sheetPressed = -1;
			}
			default -> state = State.IDLE;
		}
	}

	/** A short touch that did not move: one left click where the finger was. */
	private static void tap(Screen s, double x, double y) {
		ScreenInput.click(s, x, y, ScreenInput.LEFT, 0);
		if (MC.screen() == s) Wynntils.keyboard(Wynntils.textBoxAt(s, x, y));
	}

	private static boolean overWidget(Screen s, double x, double y) {
		return s.getChildAt(x, y).isPresent() || (mode == Wynntils.Mode.MAP && MapTouch.overZoomHandle(s, x, y));
	}

	private static void turnPage(Screen s, boolean next) {
		swiped = true;
		// One wheel step is one page on Wynntils' books.
		ScreenInput.scroll(s, downX, downY, next ? -1 : 1);
		Actions.haptic();
	}

	/** One block on a stepped grid: finger up shows the next rows. */
	private static void step(Screen s, boolean next) {
		steps++;
		ScreenInput.scroll(s, downX, downY, next ? -1 : 1);
		Actions.haptic();
	}

	// ---- Every frame -------------------------------------------------------------------

	private static void track(Screen s) {
		long now = System.currentTimeMillis();
		double dt = lastFrame == 0 ? 0 : Math.min(0.1, (now - lastFrame) / 1000.0);
		lastFrame = now;

		resolvePress(s);
		if (tapWaiting && now - waitAt >= DOUBLE_MS) {
			tapWaiting = false;
			tap(s, waitX, waitY);
		}
		animateZoom(s, now);
		if (state == State.PINCH) {
			pinch(s);
			return;
		}
		if (state == State.IDLE) {
			fling(s, dt);
			return;
		}
		if (state == State.SWALLOW || state == State.HOLD_MENU) return;

		double[] p = fingerPos();
		double x = p[0], y = p[1];
		double dx = x - lastX, dy = y - lastY;
		sample(x, y);
		switch (state) {
			case PENDING -> {
				if (Math.hypot(x - downX, y - downY) > SLOP) beginDrag(s, x, y);
				else if (now - downAt >= WMConfig.get().inventoryHoldMs) openMenu(s);
			}
			case NATIVE -> {
				if (dx != 0 || dy != 0) ScreenInput.drag(s, x, y, ScreenInput.LEFT, dx, dy);
			}
			case SCROLL -> scrollBy(s, dy);
			case STEP -> {
				double travel = y - downY;
				while (Math.abs(travel) >= STEP * (steps + 1) && steps < 50) step(s, travel < 0);
			}
			case PAN -> {
				if (MapTouch.canControl()) MapTouch.pan(s, dx, dy);
				else ScreenInput.drag(s, x, y, ScreenInput.LEFT, dx, dy);
			}
			case SWIPE -> {
				double tx = x - downX, ty = y - downY;
				boolean horizontal = Math.abs(tx) >= Math.abs(ty);
				double d = horizontal ? tx : ty;
				if (!swiped && Math.abs(d) > SWIPE) turnPage(s, d < 0);
			}
			default -> {}
		}
		lastX = x;
		lastY = y;
	}

	private static void beginDrag(Screen s, double x, double y) {
		boolean vertical = Math.abs(y - downY) > Math.abs(x - downX);
		boolean onText = Wynntils.textBoxAt(s, downX, downY);
		switch (mode) {
			case MAP -> state = overWidget(s, downX, downY) ? State.NATIVE : State.PAN;
			case PAGED -> state = onText ? State.NATIVE : State.SWIPE;
			case STEPPED -> {
				state = vertical && !onText ? State.STEP : State.NATIVE;
				steps = 0;
			}
			case SCROLL -> state = vertical && !onText ? State.SCROLL : State.NATIVE;
			case FREE -> state = State.NATIVE;
		}
		if (state == State.NATIVE) {
			// Sliders, scroll bars, text selection and dragged things get a real press and drag.
			ScreenInput.press(s, downX, downY, ScreenInput.LEFT, 0);
			ScreenInput.drag(s, x, y, ScreenInput.LEFT, x - downX, y - downY);
		} else if (state == State.SCROLL) {
			scrollBy(s, y - downY);
		} else if (state == State.PAN) {
			if (MapTouch.canControl()) MapTouch.pan(s, x - downX, y - downY);
		}
		lastX = x;
		lastY = y;
	}

	/** Moves the list with the finger: content follows it, one wheel step per NOTCH pixels. */
	private static void scrollBy(Screen s, double fingerDy) {
		scrollAcc += fingerDy;
		int guard = 0;
		while (Math.abs(scrollAcc) >= NOTCH && guard++ < 20) {
			double step = Math.signum(scrollAcc);
			scrollAcc -= step * NOTCH;
			// Finger up (negative) scrolls down, like a wheel turned towards you.
			ScreenInput.scroll(s, downX, downY, step);
		}
	}

	private static void fling(Screen s, double dt) {
		if (dt <= 0 || (flingVX == 0 && flingVY == 0)) return;
		double decay = Math.exp(-dt * 5);
		if (mode == Wynntils.Mode.MAP && MapTouch.canControl()) {
			MapTouch.pan(s, flingVX * dt, flingVY * dt);
		} else if (mode == Wynntils.Mode.SCROLL) {
			scrollBy(s, flingVY * dt);
		}
		flingVX *= decay;
		flingVY *= decay;
		if (Math.hypot(flingVX, flingVY) < 25) flingVX = flingVY = 0;
	}

	private static void sample(double x, double y) {
		long now = System.currentTimeMillis();
		samples.addLast(new double[] {now, x, y});
		while (samples.size() > 2 && now - samples.peekFirst()[0] > 100) samples.removeFirst();
	}

	/** Finger speed over the last 100 ms, in GUI pixels per second. */
	private static double[] velocity() {
		if (samples.size() < 2) return new double[] {0, 0};
		double[] a = samples.peekFirst(), b = samples.peekLast();
		double t = (b[0] - a[0]) / 1000.0;
		if (t <= 0.01 || System.currentTimeMillis() - b[0] > 60) return new double[] {0, 0};
		double max = 2500;
		return new double[] {clamp((b[1] - a[1]) / t, max), clamp((b[2] - a[2]) / t, max)};
	}

	private static double clamp(double v, double max) {
		return Math.max(-max, Math.min(max, v));
	}

	// ---- Maps: pinch and double tap -----------------------------------------------------

	private static void startPinch(Screen s) {
		if (state == State.NATIVE) ScreenInput.release(s, lastX, lastY, ScreenInput.LEFT, 0);
		sheet = null;
		tapWaiting = false;
		flingVX = flingVY = 0;
		if (Wynntils.mode(s) != Wynntils.Mode.MAP || !MapTouch.canControl()) {
			state = State.SWALLOW;
			return;
		}
		mode = Wynntils.Mode.MAP;
		state = State.PINCH;
		double[] c = centroid();
		pinchD0 = Math.max(10, spread());
		pinchScale0 = MapTouch.scale(s);
		double[] w = MapTouch.worldAt(s, c[0], c[1]);
		pinchWX = w[0];
		pinchWZ = w[1];
	}

	private static void pinch(Screen s) {
		if (fingers.size() < 2) return;
		double[] c = centroid();
		float level = MapTouch.levelForScale(s, (float) (pinchScale0 * spread() / pinchD0));
		// Keep the spot that was between the fingers under them: zooming and two-finger panning at once.
		MapTouch.zoomAround(s, level, c[0], c[1], pinchWX, pinchWZ);
	}

	private static double[] centroid() {
		double x = 0, y = 0;
		int n = 0;
		for (double[] f : fingers.values()) {
			if (n++ == 2) break;
			x += f[0];
			y += f[1];
		}
		return new double[] {x / Math.max(1, n), y / Math.max(1, n)};
	}

	private static double spread() {
		var it = fingers.values().iterator();
		double[] a = it.next(), b = it.next();
		return Math.hypot(a[0] - b[0], a[1] - b[1]);
	}

	private static void doubleTapZoom(Screen s, double x, double y) {
		if (!MapTouch.canControl()) {
			ScreenInput.scroll(s, x, y, 2);
			return;
		}
		double[] w = MapTouch.worldAt(s, x, y);
		float from = MapTouch.zoom(s), to = MapTouch.levelForScale(s, MapTouch.scale(s) * 2);
		zoomAnim = new ZoomAnim(from, to, x, y, w[0], w[1], System.currentTimeMillis());
		Actions.haptic();
	}

	private static void animateZoom(Screen s, long now) {
		ZoomAnim z = zoomAnim;
		if (z == null) return;
		float t = Math.min(1f, (now - z.start()) / 220f);
		float e = 1 - (1 - t) * (1 - t) * (1 - t);
		MapTouch.zoomAround(s, z.from() + (z.to() - z.from()) * e, z.ax(), z.ay(), z.wx(), z.wz());
		if (t >= 1) zoomAnim = null;
	}

	// ---- Hold menu -----------------------------------------------------------------------

	private static void openMenu(Screen s) {
		state = State.HOLD_MENU;
		sheetPressed = -1;
		double x = downX, y = downY;
		List<String> tooltip = TooltipCapture.lastFrameText();
		List<ActionSheet.Item> items = mode == Wynntils.Mode.MAP ? MapTouch.actions(s, x, y) : null;
		String title = null;
		if (items == null) {
			items = new ArrayList<>();
			for (ClickHints.Hint h : ClickHints.parse(tooltip)) {
				items.add(new ActionSheet.Item(h.label(), () -> ScreenInput.click(s, x, y, h.button(), h.mods())));
			}
			if (items.isEmpty()) {
				// Nothing named in the tooltip: offer the plain clicks.
				items.add(new ActionSheet.Item("Right-click", () -> ScreenInput.click(s, x, y, ScreenInput.RIGHT, 0)));
				items.add(new ActionSheet.Item("Middle-click", () -> ScreenInput.click(s, x, y, ScreenInput.MIDDLE, 0)));
				items.add(new ActionSheet.Item("Shift-click", () -> ScreenInput.click(s, x, y, ScreenInput.LEFT, ScreenInput.SHIFT)));
				items.add(new ActionSheet.Item("Shift right-click", () -> ScreenInput.click(s, x, y, ScreenInput.RIGHT, ScreenInput.SHIFT)));
			}
			// The thing's name heads the menu (not an instruction line such as "Click to ...").
			if (!tooltip.isEmpty() && !tooltip.get(0).isBlank() && !tooltip.get(0).matches("(?i)^(click|left|right|middle|shift|alt|ctrl).*")) title = tooltip.get(0);
		}
		sheet = new ActionSheet(title, items);
		sheet.place(x, y, s.width, s.height);
		Actions.haptic();
	}

	// ---- Drawing -------------------------------------------------------------------------

	/**
	 * The ✕ goes above the screen's panel. Wynntils centres its panel textures and keeps their
	 * corner in offsetX/offsetY fields; screens without them (maps, full-screen layouts) get the
	 * screen's corner.
	 */
	private static dev.wynnmobile.gui.CloseButton.Menu menuBox(Screen s) {
		if (s.getClass().getSimpleName().equals("EmoteWheelConfigScreen")) return null; // not centred
		Integer ox = intField(s, "offsetX"), oy = intField(s, "offsetY");
		if (ox == null || oy == null || ox <= 0 || oy < 0 || ox * 2 >= s.width || oy * 2 >= s.height) return null;
		return new dev.wynnmobile.gui.CloseButton.Menu(ox, oy, s.width - ox, s.height - oy);
	}

	private static Integer intField(Object o, String name) {
		for (Class<?> c = o.getClass(); c != null && c != Screen.class; c = c.getSuperclass()) {
			try {
				java.lang.reflect.Field f = c.getDeclaredField(name);
				if (f.getType() != int.class) return null;
				f.setAccessible(true);
				return f.getInt(o);
			} catch (NoSuchFieldException e) {
				// keep looking in the superclass
			} catch (ReflectiveOperationException | RuntimeException e) {
				return null;
			}
		}
		return null;
	}

	private static boolean onClose(Screen s, double x, double y) {
		if (!dev.wynnmobile.gui.CloseButton.placed(s)) dev.wynnmobile.gui.CloseButton.place(null, s, menuBox(s), false);
		return dev.wynnmobile.gui.CloseButton.hit(s, x, y);
	}

	private static void afterRender(GuiGraphics g, Screen s) {
		if (s != screen || !WynnMobile.isActive()) return;
		track(s);
		if (MC.screen() != s) return; // a tap opened another screen
		TooltipCapture.endFrame();
		// Placed before any of our drawing, so only the screen's own drawing counts as its panel's top.
		dev.wynnmobile.gui.CloseButton.place(g, s, menuBox(s), state != State.IDLE);
		Font font = Minecraft.getInstance().font;
		//? if >=1.21.6 {
		g.nextStratum();
		//?} else {
		/*Draw.push(g);
		Draw.translate3(g, 500);
		*///?}
		long now = System.currentTimeMillis();
		if (state == State.PENDING) {
			// A ring that fills while the finger is held, so the hold menu is discoverable.
			float t = Math.min(1f, (now - downAt) / (float) WMConfig.get().inventoryHoldMs);
			if (t > 0.3f) {
				float a = (t - 0.3f) / 0.7f;
				Draw.ring(g, (float) downX, (float) downY, 8 + 6 * a, Draw.alpha(0xFFFFFF, 0.25f + 0.5f * a));
			}
		}
		dev.wynnmobile.gui.CloseButton.draw(g, s);
		drawHint(g, s, font);
		if (sheet != null) sheet.render(g);
		//? if <1.21.6 {
		/*Draw.pop(g);
		*///?}
	}

	/** One faint line in the bottom-left corner naming the gestures, like the inventory's. */
	private static void drawHint(GuiGraphics g, Screen s, Font font) {
		String hint = switch (Wynntils.mode(s)) {
			case MAP -> "Tap: select   Drag: move   Pinch or double tap: zoom   Hold: more";
			case PAGED -> "Tap: select   Swipe: turn page   Hold: more";
			case STEPPED -> "Tap: select   Drag up or down: more rows   Hold: more";
			case FREE -> "Tap: select   Drag: move it   Hold: more";
			case SCROLL -> "Tap: select   Drag: scroll   Hold: more";
		};
		if (sheet != null) hint = "Tap an action   Tap elsewhere: close";
		float sc = 0.6f;
		int max = Math.round((s.width - 8) / sc);
		while (font.width(hint) > max && hint.lastIndexOf("   ") > 0) hint = hint.substring(0, hint.lastIndexOf("   "));
		Draw.push(g);
		Draw.translate(g, 4, s.height - 8);
		Draw.scale(g, sc);
		g.drawString(font, hint, 0, 0, 0xB0B4BCCB, true);
		Draw.pop(g);
	}
}
