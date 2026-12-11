package dev.wynnmobile.gui;

import dev.wynnmobile.MC;
import dev.wynnmobile.WynnMobile;
import dev.wynnmobile.gui.wynntils.ScreenInput;
import dev.wynnmobile.gui.wynntils.WynntilsTouch;
import dev.wynnmobile.mixin.AbstractScrollAreaInvoker;
import java.util.ArrayDeque;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * One-finger drag scrolling for every other menu with a list: Options, Mod Menu, mod config
 * screens, server and world lists, resource packs. The list follows the finger and keeps going a
 * little after a flick, like a phone.
 *
 * <ul>
 *   <li>Tap: what a click does there (one click, when the finger lifts).</li>
 *   <li>Drag up or down on a list: scroll it.</li>
 *   <li>Drag sideways (a slider, selecting text), or drag a scroll bar: the widget gets the drag.</li>
 * </ul>
 *
 * The launcher turns each touch into a left click. On a screen with a list, that click is held back
 * until the finger lifts or moves, so a drag that starts on a button scrolls instead of pressing
 * it. Touches outside any list go straight through, a frame late. Container screens
 * (InventoryTouch), Wynntils' screens (WynntilsTouch), chat (ChatTouch) and our own screens have their own gestures
 * and are left alone.
 */
public final class MenuDrag {
	private static final double SLOP = 6;
	/** Finger travel per wheel step, for lists that only scroll by wheel. */
	private static final double NOTCH = 12;

	private enum State { IDLE, PENDING, NATIVE, SCROLL, SWALLOW }

	private static State state = State.IDLE;
	private static Screen screen;
	private static boolean pressPending;
	private static double downX, downY, lastX, lastY;
	/** The list being dragged: a vanilla scroll area (moved by pixels), or any other list (by wheel). */
	private static AbstractScrollArea area;
	private static GuiEventListener wheelList;
	private static double wheelAcc;
	private static final ArrayDeque<double[]> samples = new ArrayDeque<>();
	private static double flingV;
	private static long lastFrame;

	private MenuDrag() {}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, s, width, height) -> {
			if (!WynnMobile.isActive() || excluded(s)) return;
			//? if >=26.4 {
			/*ScreenEvents.afterExtract(s).register((x, g) -> frame(s));
			*///?} else if >=26.1 {
			/*ScreenEvents.afterExtract(s).register((x, g, mx, my, delta) -> frame(s));
			*///?} else {
			ScreenEvents.afterRender(s).register((x, g, mx, my, delta) -> frame(s));
			//?}
			ScreenEvents.remove(s).register(x -> {
				if (screen == x) reset();
			});
		});
	}

	private static void reset() {
		state = State.IDLE;
		screen = null;
		pressPending = false;
		area = null;
		wheelList = null;
		flingV = 0;
		samples.clear();
	}

	/** Screens with their own touch gestures. */
	private static boolean excluded(Screen s) {
		return s instanceof AbstractContainerScreen<?> || s instanceof WMScreen || s instanceof net.minecraft.client.gui.screens.ChatScreen;
	}

	/** True when this screen's touches should come here: it has a list to drag. */
	public static boolean handles(Screen s) {
		if (!WynnMobile.isActive() || s == null || excluded(s) || WynntilsTouch.handles(s)) return false;
		if (state != State.IDLE && s == screen) return true;
		return hasList(s);
	}

	private static boolean hasList(ContainerEventHandler parent) {
		for (GuiEventListener c : parent.children()) {
			if (c instanceof AbstractScrollArea || isWheelList(c)) return true;
			if (c instanceof ContainerEventHandler ce && hasList(ce)) return true;
		}
		return false;
	}

	/**
	 * A list from a mod that does not use vanilla's scroll area (Cloth Config, Sodium...). Known only
	 * by its class names, so it is scrolled with the wheel, which any list understands.
	 */
	private static boolean isWheelList(GuiEventListener c) {
		if (!(c instanceof ContainerEventHandler)) return false;
		for (Class<?> k = c.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
			if (k.getName().startsWith("net.minecraft.")) return false;
			String n = k.getSimpleName();
			if (n.contains("List") || n.contains("Scroll")) return true;
		}
		return false;
	}

	/** The innermost list under a point. */
	private static GuiEventListener listAt(ContainerEventHandler parent, double x, double y) {
		for (GuiEventListener c : parent.children()) {
			if (!c.isMouseOver(x, y)) continue;
			if (c instanceof ContainerEventHandler ce) {
				GuiEventListener inner = listAt(ce, x, y);
				if (inner != null) return inner;
			}
			if (c instanceof AbstractScrollArea || isWheelList(c)) return c;
		}
		return null;
	}

	/** Two fingers started scrolling: this finger's touch does nothing more. */
	public static void cancel() {
		if (state == State.NATIVE && screen != null) ScreenInput.release(screen, lastX, lastY, ScreenInput.LEFT, 0);
		if (state != State.IDLE) state = State.SWALLOW;
		pressPending = false;
		flingV = 0;
	}

	// ---- Input from the launcher ---------------------------------------------------------

	/** The launcher's left button. Returns true when the touch is ours (the screen must not get it). */
	public static boolean onButton(Screen s, int action) {
		if (action == 1) {
			if (state == State.NATIVE && screen != null) ScreenInput.release(screen, lastX, lastY, ScreenInput.LEFT, 0);
			screen = s;
			flingV = 0;
			// The press can arrive before the launcher moves the cursor to the finger: where it is
			// pressed is read on the next frame.
			pressPending = true;
			state = State.PENDING;
			return true;
		}
		if (action != 0 || state == State.IDLE || s != screen) return false;
		resolvePress(s);
		double x = ScreenInput.mouseX(), y = ScreenInput.mouseY();
		switch (state) {
			case PENDING -> tap(s);
			case NATIVE -> {
				if (x != lastX || y != lastY) ScreenInput.drag(s, x, y, ScreenInput.LEFT, x - lastX, y - lastY);
				ScreenInput.release(s, x, y, ScreenInput.LEFT, 0);
			}
			case SCROLL -> {
				sample(x, y);
				flingV = velocity();
			}
			default -> {}
		}
		state = State.IDLE;
		return true;
	}

	/** When and where the last tap was: a second one there soon after is a double click (join a world or server). */
	private static long lastTapAt;
	private static double tapX, tapY;

	private static void tap(Screen s) {
		long now = System.currentTimeMillis();
		boolean dbl = now - lastTapAt < 300 && Math.hypot(downX - tapX, downY - tapY) < 8;
		lastTapAt = dbl ? 0 : now;
		tapX = downX;
		tapY = downY;
		s.mouseMoved(downX, downY);
		//? if >=1.21.9 {
		s.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(downX, downY, new net.minecraft.client.input.MouseButtonInfo(ScreenInput.LEFT, 0)), dbl);
		//?} else {
		/*s.mouseClicked(downX, downY, ScreenInput.LEFT);
		*///?}
		if (MC.screen() == s) ScreenInput.release(s, downX, downY, ScreenInput.LEFT, 0);
	}

	private static void resolvePress(Screen s) {
		if (!pressPending) return;
		pressPending = false;
		double x = ScreenInput.mouseX(), y = ScreenInput.mouseY();
		downX = lastX = x;
		downY = lastY = y;
		samples.clear();
		sample(x, y);
		wheelAcc = 0;
		area = null;
		wheelList = null;
		GuiEventListener list = listAt(s, x, y);
		if (list instanceof AbstractScrollArea a) {
			if (((AbstractScrollAreaInvoker) a).wynnmobile$isOverScrollbar(x, y)) {
				native_(s, x, y); // the scroll bar itself drags as before
				return;
			}
			area = a;
		} else if (list != null) {
			wheelList = list;
		} else {
			native_(s, x, y); // not on a list: an ordinary press
		}
	}

	private static void native_(Screen s, double x, double y) {
		state = State.NATIVE;
		ScreenInput.press(s, downX, downY, ScreenInput.LEFT, 0);
		if (x != downX || y != downY) ScreenInput.drag(s, x, y, ScreenInput.LEFT, x - downX, y - downY);
		lastX = x;
		lastY = y;
	}

	// ---- Every frame -----------------------------------------------------------------------

	private static void frame(Screen s) {
		long now = System.currentTimeMillis();
		double dt = lastFrame == 0 ? 0 : Math.min(0.1, (now - lastFrame) / 1000.0);
		lastFrame = now;
		if (s != screen) return;
		if (state == State.IDLE) {
			fling(s, dt);
			return;
		}
		resolvePress(s);
		if (MC.screen() != s) return;
		double x = ScreenInput.mouseX(), y = ScreenInput.mouseY();
		switch (state) {
			case PENDING -> {
				if (Math.hypot(x - downX, y - downY) > SLOP) {
					if (Math.abs(y - downY) > Math.abs(x - downX)) {
						// Up or down on a list: scroll it, from where the finger first went down.
						state = State.SCROLL;
						scrollBy(s, y - downY);
					} else {
						native_(s, x, y); // sideways: sliders, text selection
					}
				}
			}
			case NATIVE -> {
				if (x != lastX || y != lastY) ScreenInput.drag(s, x, y, ScreenInput.LEFT, x - lastX, y - lastY);
			}
			case SCROLL -> scrollBy(s, y - lastY);
			default -> {}
		}
		sample(x, y);
		lastX = x;
		lastY = y;
	}

	/** Moves the list with the finger: content follows it. */
	private static boolean scrollBy(Screen s, double fingerDy) {
		if (area != null) {
			double before = area.scrollAmount();
			area.setScrollAmount(before - fingerDy);
			return area.scrollAmount() != before;
		}
		if (wheelList == null) return false;
		wheelAcc += fingerDy;
		int guard = 0;
		while (Math.abs(wheelAcc) >= NOTCH && guard++ < 20) {
			double step = Math.signum(wheelAcc);
			wheelAcc -= step * NOTCH;
			// Finger down (positive) shows what is above, like a wheel turned away from you.
			ScreenInput.scroll(s, downX, downY, step);
		}
		return true;
	}

	private static void fling(Screen s, double dt) {
		if (dt <= 0 || flingV == 0) return;
		if (!scrollBy(s, flingV * dt)) flingV = 0; // reached an end
		flingV *= Math.exp(-dt * 5);
		if (Math.abs(flingV) < 25) flingV = 0;
	}

	private static void sample(double x, double y) {
		long now = System.currentTimeMillis();
		samples.addLast(new double[] {now, y});
		while (samples.size() > 2 && now - samples.peekFirst()[0] > 100) samples.removeFirst();
	}

	/** Finger speed over the last 100 ms, in GUI pixels per second (0 if it stopped before lifting). */
	private static double velocity() {
		if (samples.size() < 2) return 0;
		double[] a = samples.peekFirst(), b = samples.peekLast();
		double t = (b[0] - a[0]) / 1000.0;
		if (t <= 0.01 || System.currentTimeMillis() - b[0] > 60) return 0;
		return Math.max(-2500, Math.min(2500, (b[1] - a[1]) / t));
	}
}
