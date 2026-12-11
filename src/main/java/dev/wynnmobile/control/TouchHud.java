package dev.wynnmobile.control;

import dev.wynnmobile.Actions;
import dev.wynnmobile.WynnMobile;
import dev.wynnmobile.camera.ActionCamera;
import dev.wynnmobile.combat.SpellCaster;
import dev.wynnmobile.config.WMConfig;
import dev.wynnmobile.gui.SettingsScreen;
import dev.wynnmobile.target.Targeting;
import dev.wynnmobile.wynn.CharacterScreen;
import dev.wynnmobile.touch.ProxyClient;
import dev.wynnmobile.touch.TouchEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Owns every on-screen control and routes fingers to them. */
public final class TouchHud {
	private static final Object JOYSTICK = new Object(), CAMERA = new Object(), HOTBAR = new Object(), IGNORED = new Object(), SWIPE = new Object();

	private static final Map<Integer, Pointer> pointers = new HashMap<>();
	private static final List<Control> controls = new ArrayList<>();
	private static float lastW = -1, lastH = -1;
	private static boolean wasInGame;
	public static float unit = 20;

	// Joystick state, read by the movement mixin.
	public static float moveX, moveY; // -1..1, +y = forward
	public static boolean sprint, jumpHeld, sneakToggled;
	/** Ticks left of a short sneak tap (advances Wynncraft dialogue without toggling sneak). */
	public static int sneakPulseTicks;
	private static Pointer joyPointer;
	private static float joyCx, joyCy, joyR;
	private static WMConfig.Placement joyHome;

	private static int attackTicks;
	/** When a button opened a menu; mouse clicks right after are the same touch and are dropped. */
	public static long screenOpenedAt;
	/** Fingers that went down while a menu was open and have not lifted yet. */
	private static final java.util.Set<Integer> heldOverMenu = new java.util.HashSet<>();
	private static boolean attackDragging, attackRepeating;
	/** Holding Attack still this long starts repeated attacks. */
	private static final long ATTACK_HOLD_MS = 250;

	/** How far a finger may wobble on Attack and still count as a tap (GUI pixels). */
	private static float attackJitter() {
		return Math.max(6f, unit * 0.35f);
	}

	private TouchHud() {}

	/**
	 * Something on screen that a plain tap (not a drag) can act on, such as Wynncraft's dialogue
	 * box or a Wynntils HUD overlay. Checked in order when a finger lifts from the world (look area
	 * or joystick side) without moving; the first that returns true takes the tap, otherwise the
	 * tap faces the spot as before. One tap = one action.
	 */
	@FunctionalInterface
	public interface TapHandler {
		boolean tap(float x, float y);
	}

	public static final List<TapHandler> tapHandlers = new ArrayList<>(List.of(dev.wynnmobile.wynn.DialogueTap::tap, dev.wynnmobile.gui.wynntils.WynntilsHud::tap));

	/**
	 * Raw touches while a menu (screen) is open, in GUI pixels. The launcher also turns each touch
	 * into mouse input for the screen; listeners add what a mouse can't do (two-finger scroll).
	 */
	@FunctionalInterface
	public interface ScreenTouchListener {
		void touch(TouchEvent e, float x, float y);
	}

	public static final List<ScreenTouchListener> screenTouchListeners = new ArrayList<>();

	static {
		screenTouchListeners.add(TouchHud::screenScroll);
	}

	private static void worldTap(float x, float y) {
		for (TapHandler h : tapHandlers) {
			if (h.tap(x, y)) return;
		}
		Targeting.tap(x, y);
	}

	// ---------------------------------------------------------------- setup

	public static List<Control> controls() {
		if (controls.isEmpty()) build();
		return controls;
	}

	private static Control add(Control c) {
		controls.add(c);
		return c;
	}

	private static void build() {
		Minecraft mc = Minecraft.getInstance();

		Control attack = add(new Control("attack", 1.25f, "Attack"));
		attack.color = 0x5A2A2A;
		attack.accent = 0xFF8A80;
		attack.subLabel = () -> dev.wynnmobile.combat.ClassDetector.isArcher() ? "R" : "L";
		// Attack and the ring around it are also an aim pad:
		//   tap (no drag) -> attack on release; hold still -> repeated attacks (if enabled);
		//   drag past a small jitter margin -> turns the camera, and releasing does not attack.
		attack.touchScale = 1.8f;
		attack.onPress = () -> {
			attackTicks = 0;
			attackDragging = false;
			attackRepeating = false;
		};
		attack.whileHeld = () -> {
			WMConfig cfg = WMConfig.get();
			Pointer p = attack.heldBy;
			if (p == null || !cfg.holdToRepeatAttack) return;
			if (!attackRepeating) {
				if (attackDragging || System.currentTimeMillis() - p.downAt < ATTACK_HOLD_MS) return;
				attackRepeating = true;
				attackTicks = 0;
				Actions.basicAttack();
			} else if (++attackTicks % Math.max(1, cfg.attackRepeatTicks) == 0) {
				Actions.basicAttack();
			}
		};
		attack.onDrag = (p, dx, dy) -> {
			if (!attackDragging) {
				float mx = p.x - p.startX, my = p.y - p.startY;
				if (mx * mx + my * my < attackJitter() * attackJitter()) return; // still a tap
				attackDragging = true;
				return; // turning starts with the next movement, so crossing the margin causes no jump
			}
			if (ActionCamera.isActive()) ActionCamera.aimFromDrag(p.x - p.startX, p.y - p.startY);
			else turnCamera(dx, dy, WMConfig.get().attackAimSensitivity);
		};
		attack.onRelease = () -> {
			ActionCamera.stopAim();
			if (!attackDragging && !attackRepeating) Actions.basicAttack();
			attackDragging = attackRepeating = false;
		};

		for (int i = 0; i < 4; i++) {
			final int spell = i;
			Control s = add(new Control("spell" + (i + 1), 0.72f, String.valueOf(i + 1)));
			s.color = 0x23324F;
			s.accent = 0x8AB4FF;
			s.subLabel = () -> SpellCaster.comboLabel(spell);
			s.onPress = () -> SpellCaster.press(spell);
			s.onDrag = (p, dx, dy) -> {
				if (!ActionCamera.isActive()) turnCamera(dx, dy, WMConfig.get().attackAimSensitivity);
			};
		}

		Control jump = add(new Control("jump", 0.8f, "Jump"));
		jump.onPress = () -> jumpHeld = true;
		jump.onRelease = () -> jumpHeld = false;

		Control use = add(new Control("interact", 0.72f, "Use"));
		use.color = 0x2C4A2C;
		use.accent = 0x9CE29C;
		// Hidden while a dialogue is up: you answer by tapping the box, and Use would sit on top of it.
		use.visible = () -> !dev.wynnmobile.wynn.DialogueTap.enabled() && canInteract();
		use.onPress = Actions::useItem;

		Control sneak = add(new Control("sneak", 0.6f, "Sneak"));
		sneak.highlighted = () -> sneakToggled;
		sneak.onPress = () -> sneakToggled = !sneakToggled;

		Control special = add(new Control("special", 0.55f, "F"));
		special.subLabel = () -> "ult";
		special.onPress = () -> Actions.tapKey(mc.options.keySwapOffhand);

		Control esc = add(new Control("menu", 0.45f, "Esc"));
		esc.square = true;
		esc.onPress = () -> mc.pauseGame(false);

		Control inv = add(new Control("inventory", 0.45f, "Inv"));
		inv.square = true;
		inv.onPress = () -> Actions.tapKey(mc.options.keyInventory);

		Control chat = add(new Control("chat", 0.45f, "Chat"));
		chat.square = true;
		chat.onPress = () -> Actions.tapKey(mc.options.keyChat);

		Control cam = add(new Control("camera", 0.45f, "Cam"));
		cam.square = true;
		cam.highlighted = ActionCamera::isEnabled;
		cam.onPress = ActionCamera::toggle;

		Control persp = add(new Control("perspective", 0.45f, "F5"));
		persp.square = true;
		persp.visible = () -> !ActionCamera.isEnabled();
		persp.onPress = () -> Actions.tapKey(mc.options.keyTogglePerspective);

		Control gyro = add(new Control("gyro", 0.45f, "Gyro"));
		gyro.square = true;
		gyro.visible = () -> dev.wynnmobile.Platform.isAndroid();
		gyro.highlighted = () -> WMConfig.get().gyroEnabled && dev.wynnmobile.gyro.GyroAim.isAvailable();
		gyro.onPress = () -> {
			WMConfig.get().gyroEnabled = !WMConfig.get().gyroEnabled;
			WMConfig.save();
		};

		Control settings = add(new Control("settings", 0.45f, "⚙"));
		settings.square = true;
		settings.onPress = () -> dev.wynnmobile.MC.setScreen(new SettingsScreen(null));

		buildCharacterScreen();
	}

	/**
	 * Wynncraft's character selection and creation are scenes in the world. There the combat HUD
	 * makes no sense, so it is replaced by controls for exactly what those screens take:
	 * selection: Play (left click), All characters (right click, opens the list);
	 * creation: previous/next class (one scroll notch each), Choose (left click), Back (right click).
	 */
	private static void buildCharacterScreen() {
		Runnable escPress = null, settingsPress = null;
		for (Control c : controls) {
			if (c.id.equals("menu")) escPress = c.onPress;
			if (c.id.equals("settings")) settingsPress = c.onPress;
			java.util.function.BooleanSupplier normal = c.visible;
			c.visible = () -> !CharacterScreen.active() && normal.getAsBoolean();
		}
		java.util.function.BooleanSupplier select = () -> CharacterScreen.mode() == CharacterScreen.Mode.SELECT;
		java.util.function.BooleanSupplier create = () -> CharacterScreen.mode() == CharacterScreen.Mode.CREATE;

		Control play = add(new Control("cs_play", 0.95f, "Play"));
		play.editable = false;
		play.color = 0x1E3A24;
		play.accent = 0x9CE29C;
		play.visible = select;
		play.onPress = () -> {
			Actions.leftClick();
			// Joining: the selection buttons go now, not when the action bar times out (they would
			// stay on the black loading screen). If the scene stays, its action bar brings them back.
			CharacterScreen.reset();
		};

		Control list = add(new Control("cs_list", 0.85f, "List"));
		list.editable = false;
		list.subLabel = () -> "characters";
		list.visible = select;
		list.onPress = Actions::useItem;

		Control choose = add(new Control("cc_choose", 0.95f, "Choose"));
		choose.editable = false;
		choose.color = 0x1E3A24;
		choose.accent = 0x9CE29C;
		choose.visible = create;
		choose.onPress = Actions::leftClick;

		Control back = add(new Control("cc_back", 0.6f, "Back"));
		back.editable = false;
		back.visible = () -> create.getAsBoolean() && CharacterScreen.canReturn();
		back.onPress = Actions::useItem;

		// Esc and settings: in the bottom-left corner here, clear of the Wynncraft logo.
		Control csEsc = add(new Control("cs_menu", 0.45f, "Esc"));
		csEsc.editable = false;
		csEsc.square = true;
		csEsc.visible = CharacterScreen::active;
		csEsc.onPress = escPress;
		Control csSettings = add(new Control("cs_settings", 0.45f, "\u2699"));
		csSettings.editable = false;
		csSettings.square = true;
		csSettings.visible = CharacterScreen::active;
		csSettings.onPress = settingsPress;

		Control prev = add(new Control("cc_prev", 0.8f, "<"));
		prev.editable = false;
		prev.square = true;
		prev.visible = create;
		prev.onPress = () -> Actions.scroll(1);

		Control next = add(new Control("cc_next", 0.8f, ">"));
		next.editable = false;
		next.square = true;
		next.visible = create;
		next.onPress = () -> Actions.scroll(-1);
	}

	/** Default positions, expressed relative to screen corners in layout units. */
	private static WMConfig.Placement defaultPlacement(String id, float w, float h, float u) {
		float ax = w - 2.0f * u, ay = h - 2.0f * u; // attack centre
		float sr = 2.75f * u;
		return switch (id) {
			case "attack" -> frac(ax, ay, w, h);
			case "spell1" -> polar(ax, ay, sr, 196, w, h);
			case "spell2" -> polar(ax, ay, sr, 164, w, h);
			case "spell3" -> polar(ax, ay, sr, 132, w, h);
			case "spell4" -> polar(ax, ay, sr, 100, w, h);
			case "jump" -> polar(ax, ay, sr, 66, w, h);
			case "interact" -> frac(ax - 4.9f * u, ay - 0.6f * u, w, h);
			case "special" -> frac(w - 0.8f * u, ay - 4.6f * u, w, h);
			case "sneak" -> frac(4.4f * u, h - 1.0f * u, w, h);
			case "menu" -> frac(0.75f * u, 0.75f * u, w, h);
			case "inventory" -> frac(1.85f * u, 0.75f * u, w, h);
			case "chat" -> frac(2.95f * u, 0.75f * u, w, h);
			case "camera" -> frac(4.05f * u, 0.75f * u, w, h);
			case "perspective" -> frac(5.15f * u, 0.75f * u, w, h);
			case "cs_play", "cc_choose" -> frac(w / 2f - 1.2f * u, h - 2.4f * u, w, h);
			case "cs_list", "cc_back" -> frac(w / 2f + 1.3f * u, h - 2.4f * u, w, h);
			case "cc_prev" -> frac(1.3f * u, h / 2f, w, h);
			case "cc_next" -> frac(w - 1.3f * u, h / 2f, w, h);
			case "gyro" -> frac(7.35f * u, 0.75f * u, w, h);
			case "settings" -> frac(6.25f * u, 0.75f * u, w, h);
			case "cs_menu" -> frac(0.75f * u, h - 0.75f * u, w, h);
			case "cs_settings" -> frac(1.85f * u, h - 0.75f * u, w, h);
			case "joystick" -> frac(2.4f * u, h - 2.6f * u, w, h);
			default -> new WMConfig.Placement(0.5f, 0.5f, 1f);
		};
	}

	private static WMConfig.Placement frac(float x, float y, float w, float h) {
		return new WMConfig.Placement(x / w, y / h, 1f);
	}

	private static WMConfig.Placement polar(float cx, float cy, float r, float deg, float w, float h) {
		double a = Math.toRadians(deg);
		return frac(cx + (float) (Math.cos(a) * r), cy - (float) (Math.sin(a) * r), w, h);
	}

	public static void layout(float w, float h) {
		WMConfig cfg = WMConfig.get();
		unit = Math.min(w, h) / 9f * cfg.scale;
		for (Control c : controls()) {
			c.placement = cfg.placement(c.id, defaultPlacement(c.id, w, h, unit));
			c.layout(w, h, unit);
		}
		joyHome = cfg.placement("joystick", defaultPlacement("joystick", w, h, unit));
		joyR = 1.35f * unit * joyHome.size;
		if (joyPointer == null) {
			joyCx = joyHome.x * w;
			joyCy = joyHome.y * h;
		}
		lastW = w;
		lastH = h;
	}

	/** Forget saved positions so defaults apply again. */
	public static void resetLayout() {
		WMConfig.get().layout.clear();
		lastW = -1;
	}

	public static WMConfig.Placement joystickPlacement() { return joyHome; }

	/** Re-read sizes and positions on the next frame (after settings change). */
	public static void resetLayoutCache() {
		lastW = -1;
	}

	// ---------------------------------------------------------------- input

	/** Called once per frame before the world renders. */
	public static void frame() {
		Minecraft mc = Minecraft.getInstance();
		ProxyClient proxy = WynnMobile.proxy();
		boolean inGame = WynnMobile.isActive() && dev.wynnmobile.MC.screen() == null && mc.player != null && !dev.wynnmobile.MC.overlayOpen();
		float w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
		if (w != lastW || h != lastH) layout(w, h);
		dev.wynnmobile.gui.ChatTouch.frame();
		dev.wynnmobile.gui.TextSync.frame();

		boolean inScreen = WynnMobile.isActive() && dev.wynnmobile.MC.screen() != null;
		if (inGame != wasInGame) TwoFingerScroll.clear();
		wasInGame = inGame;
		if (proxy != null) {
			TouchEvent e;
			while ((e = proxy.events().poll()) != null) {
				if (!inGame) {
					// A finger that went down on a menu: when the menu closes under it, the rest of that
					// touch must not reach the game (no tap on what was behind the menu, no camera turn).
					switch (e.type()) {
						case DOWN_OR_MOVE -> heldOverMenu.add(e.id());
						case UP -> heldOverMenu.remove(e.id());
						case CLEAR -> heldOverMenu.clear();
					}
					if (inScreen) for (ScreenTouchListener l : screenTouchListeners) l.touch(e, e.x() * w, e.y() * h);
					// Menus get their fingers too (Wynntils maps pinch to zoom).
					dev.wynnmobile.gui.wynntils.WynntilsTouch.proxyEvent(e, w, h);
					continue;
				}
				if (heldOverMenu.contains(e.id()) && e.type() != TouchEvent.Type.CLEAR) {
					if (e.type() == TouchEvent.Type.UP) heldOverMenu.remove(e.id());
					continue;
				}
				switch (e.type()) {
					case DOWN_OR_MOVE -> {
						// Two-finger scroll in the world only where Wynncraft uses the wheel: character creation.
						if (CharacterScreen.mode() == CharacterScreen.Mode.CREATE) {
							TwoFingerScroll.move(e.id(), e.x() * w, e.y() * h, w, h, TouchHud::freeForScroll, () -> {});
						}
						pointer(e.id(), e.x() * w, e.y() * h);
					}
					case UP -> {
						up(e.id());
						TwoFingerScroll.up(e.id());
					}
					case CLEAR -> {
						clear();
						heldOverMenu.clear();
						TwoFingerScroll.clear();
					}
				}
			}
		}
		if (!inGame && !pointers.isEmpty()) clear();
		SpellCaster.update();
		SpellCaster.updateBuffered();
		updateGyro(inGame);
		ActionCamera.frame();
	}

	/** Fallback single pointer from the (ungrabbed) mouse, used when multi-touch is unavailable. */
	public static final int MOUSE_ID = -1;

	public static boolean usesMouseFallback() {
		ProxyClient proxy = WynnMobile.proxy();
		return proxy == null || !proxy.isConnected();
	}

	public static void pointer(int id, float x, float y) {
		Pointer p = pointers.get(id);
		if (p == null) {
			p = new Pointer(id, x, y);
			pointers.put(id, p);
			down(p);
		} else {
			move(p, x, y);
		}
	}

	private static void down(Pointer p) {
		Minecraft mc = Minecraft.getInstance();
		// A hold menu (content tracker) is open: this touch picks from it or closes it.
		if (dev.wynnmobile.gui.wynntils.WynntilsHud.sheetOpen()) {
			p.owner = IGNORED;
			dev.wynnmobile.gui.wynntils.WynntilsHud.sheetTouch(p.x, p.y);
			return;
		}
		// Hotbar
		float w = lastW, h = lastH;
		if (p.y >= h - 23 && Math.abs(p.x - w / 2) <= 91) {
			p.owner = HOTBAR;
			Actions.selectHotbar((int) ((p.x - (w / 2 - 91)) / 20));
			return;
		}
		// The dialogue box and its options take taps before any button drawn over them.
		if (dev.wynnmobile.wynn.DialogueTap.covers(p.x, p.y)) {
			p.owner = mc.player != null ? CAMERA : IGNORED;
			return;
		}
		// Buttons (topmost = last drawn)
		for (int i = controls.size() - 1; i >= 0; i--) {
			Control c = controls.get(i);
			if (c.heldBy == null && c.isVisible() && c.contains(p.x, p.y)) {
				p.owner = c;
				c.heldBy = p;
				var before = dev.wynnmobile.MC.screen();
				c.onPress.run();
				// The launcher also turns this touch into a mouse click; it must not land on the new menu.
				if (dev.wynnmobile.MC.screen() != before) screenOpenedAt = System.currentTimeMillis();
				return;
			}
		}
		if (CharacterScreen.active()) {
			p.owner = SWIPE; // no joystick or camera on the character screens: swipes switch class
			return;
		}
		// Joystick zone: left part of the screen
		WMConfig cfg = WMConfig.get();
		if (p.x < w * cfg.joystickZoneWidth && p.y > h * (1 - cfg.joystickZoneHeight) && joyPointer == null) {
			p.owner = JOYSTICK;
			joyPointer = p;
			joyCx = Math.max(joyR, Math.min(w * cfg.joystickZoneWidth - joyR * 0.3f, p.x));
			joyCy = Math.max(joyR, Math.min(h - joyR, p.y));
			updateJoystick();
			return;
		}
		p.owner = mc.player != null ? CAMERA : IGNORED;
	}

	private static void move(Pointer p, float x, float y) {
		float dx = x - p.x, dy = y - p.y;
		p.lastX = p.x;
		p.lastY = p.y;
		p.x = x;
		p.y = y;
		if (Math.abs(x - p.startX) + Math.abs(y - p.startY) > 6) p.moved = true;
		if (p.owner == JOYSTICK) {
			updateJoystick();
		} else if (p.owner == CAMERA) {
			if (ActionCamera.isActive()) ActionCamera.orbit(dx, dy);
			else turnCamera(dx, dy, 1f);
		} else if (p.owner instanceof Control c && c.onDrag != null) {
			c.onDrag.drag(p, dx, dy);
		}
	}

	public static void up(int id) {
		Pointer p = pointers.remove(id);
		if (p == null) return;
		release(p);
	}

	private static void release(Pointer p) {
		if (p.owner == JOYSTICK) {
			// A quick tap on the joystick side is a tap on the world, not a move (things you want
			// to face often end up on the left of the screen once the camera is turned).
			if (p.isTap()) worldTap(p.x, p.y);
			joyPointer = null;
			moveX = moveY = 0;
			sprint = false;
			if (joyHome != null) {
				joyCx = joyHome.x * lastW;
				joyCy = joyHome.y * lastH;
			}
		} else if (p.owner == CAMERA) {
			if (p.isTap()) worldTap(p.x, p.y);
		} else if (p.owner == SWIPE) {
			// Character creation: a sideways swipe browses classes, one notch per swipe.
			float dx = p.x - p.startX, dy = p.y - p.startY;
			if (CharacterScreen.mode() == CharacterScreen.Mode.CREATE && !TwoFingerScroll.wasUsed(p.id)
				&& Math.abs(dx) > 1.5f * unit && Math.abs(dx) > 1.5f * Math.abs(dy)) {
				Actions.scroll(dx < 0 ? -1 : 1);
				Actions.haptic();
			}
		} else if (p.owner instanceof Control c) {
			c.heldBy = null;
			c.onRelease.run();
		}
	}

	/** Two-finger scroll may start where no button, joystick or hotbar is. */
	private static boolean freeForScroll(float x, float y) {
		if (y >= lastH - 23 && Math.abs(x - lastW / 2) <= 91) return false;
		for (Control c : controls) if (c.isVisible() && c.contains(x, y)) return false;
		return true;
	}

	private static void screenScroll(TouchEvent e, float x, float y) {
		Minecraft mc = Minecraft.getInstance();
		float w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
		switch (e.type()) {
			case DOWN_OR_MOVE -> TwoFingerScroll.move(e.id(), x, y, w, h,
				// Not on widgets, and not on Wynntils' screens, which have their own drag and pinch gestures.
				(fx, fy) -> dev.wynnmobile.MC.screen() != null && !dev.wynnmobile.gui.wynntils.WynntilsTouch.handles(dev.wynnmobile.MC.screen())
					&& !dev.wynnmobile.gui.InventoryTouch.widgetAt(dev.wynnmobile.MC.screen(), fx, fy),
				() -> {
					dev.wynnmobile.gui.InventoryTouch.cancelGesture();
					dev.wynnmobile.gui.MenuDrag.cancel();
				});
			case UP -> TwoFingerScroll.up(e.id());
			case CLEAR -> TwoFingerScroll.clear();
		}
	}

	public static void clear() {
		for (Pointer p : new ArrayList<>(pointers.values())) release(p);
		pointers.clear();
	}

	private static void updateJoystick() {
		Pointer p = joyPointer;
		float dx = (p.x - joyCx) / joyR, dy = (p.y - joyCy) / joyR;
		float len = (float) Math.sqrt(dx * dx + dy * dy);
		if (len > 1) {
			dx /= len;
			dy /= len;
		}
		if (len < 0.12f) {
			moveX = moveY = 0;
		} else {
			moveX = dx;
			moveY = -dy;
		}
		sprint = len >= WMConfig.get().sprintThreshold;
	}

	private static void updateGyro(boolean inGame) {
		Minecraft mc = Minecraft.getInstance();
		WMConfig cfg = WMConfig.get();
		boolean wanted = inGame && !CharacterScreen.active() && cfg.gyroEnabled;
		dev.wynnmobile.gyro.GyroAim.setWanted(wanted);
		if (!wanted) return;
		float[] d = dev.wynnmobile.gyro.GyroAim.poll();
		if (d == null || (d[0] == 0 && d[1] == 0) ) return;
		if (cfg.gyroOnlyWhileAiming && !isAiming()) return;
		if (ActionCamera.isActive()) ActionCamera.gyroTurn(d[0], d[1]); // turns the character; the camera stays put
		else if (mc.player != null) mc.player.turn(d[0] / 0.15, d[1] / 0.15);
	}

	/** A finger is on Attack, a spell button or the look area. */
	private static boolean isAiming() {
		for (Pointer p : pointers.values()) {
			if (p.owner == CAMERA) return true;
			if (p.owner instanceof Control c && (c.id.equals("attack") || c.id.startsWith("spell"))) return true;
		}
		return false;
	}

	private static void turnCamera(float dx, float dy, float mult) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		WMConfig cfg = WMConfig.get();
		float s = cfg.lookSensitivity * mult;
		// Entity.turn scales its arguments by 0.15
		mc.player.turn(dx * s / 0.15, (cfg.invertY ? -dy : dy) * s / 0.15);
	}

	private static boolean canInteract() {
		Minecraft mc = Minecraft.getInstance();
		// Holding something usable: teleport scrolls, potions, food, trinkets, compass, quest book...
		// Every non-weapon item in Wynncraft does something on right-click (a weapon's is a spell click).
		if (mc.player != null && !mc.player.getMainHandItem().isEmpty()
			&& !dev.wynnmobile.combat.ClassDetector.isWeapon(mc.player.getMainHandItem())) return true;
		HitResult hit = mc.hitResult;
		if (hit == null || mc.level == null) return false;
		if (hit.getType() == HitResult.Type.ENTITY) return true;
		if (hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK) {
			var state = mc.level.getBlockState(b.getBlockPos());
			return mc.level.getBlockEntity(b.getBlockPos()) != null
				|| state.getMenuProvider(mc.level, b.getBlockPos()) != null
				|| Interactables.reactsToUse(state.getBlock()); // doors, fence gates, levers, buttons...
		}
		return false;
	}

	/** Called every client tick. */
	public static void tick() {
		for (Control c : controls()) {
			if (c.heldBy != null) c.whileHeld.run();
		}
		// A finger held still on the content tracker opens its menu (a tap there passes through).
		long now = System.currentTimeMillis();
		for (Pointer p : pointers.values()) {
			if (p.owner == CAMERA && !p.moved && now - p.downAt >= WMConfig.get().inventoryHoldMs
				&& dev.wynnmobile.gui.wynntils.WynntilsHud.hold(p.x, p.y)) {
				p.owner = IGNORED;
			}
		}
		if (dev.wynnmobile.MC.screen() != null) dev.wynnmobile.gui.wynntils.WynntilsHud.closeSheet();
		if (sneakPulseTicks > 0) sneakPulseTicks--;
		if (!WynnMobile.isActive()) {
			sneakToggled = false;
			jumpHeld = false;
		}
	}

	// ---------------------------------------------------------------- render

	public static void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (!WynnMobile.isActive() || dev.wynnmobile.MC.screen() != null || dev.wynnmobile.MC.hudHidden() || mc.player == null) return;
		float w = g.guiWidth(), h = g.guiHeight();
		if (w != lastW || h != lastH) layout(w, h);
		float op = WMConfig.get().opacity;
		float joyOp = joyHome != null && joyHome.opacity >= 0 ? joyHome.opacity : op;

		// Draw above the whole vanilla HUD. Since 1.21.6 the game sorts what is drawn within one
		// layer ("stratum") by texture and kind to batch it, so submission order alone does not put
		// us on top: a new stratum does. Before 1.21.6 the HUD uses depth: every vanilla HUD layer is
		// drawn 200 higher than the one before (chat ends up near 3000), while Fabric's HUD callback
		// runs at 0, so lift everything above all of them (the GUI can see up to 10000).
		//? if >=1.21.6 {
		g.nextStratum();
		//?} else {
		/*Draw.push(g);
		Draw.translate3(g, 5000);
		*///?}
		try {
			renderLayer(g, w, h, op, joyOp);
			dev.wynnmobile.gui.wynntils.WynntilsHud.render(g);
		} finally {
			//? if <1.21.6 {
			/*Draw.pop(g);
			*///?}
		}
	}

	private static void renderLayer(GuiGraphics g, float w, float h, float op, float joyOp) {
		Targeting.render(g);

		dev.wynnmobile.wynn.DialogueTap.render(g, op);

		// Joystick
		if (CharacterScreen.active()) {
			renderControls(g, op);
			return;
		}
		boolean held = joyPointer != null;
		float base = held ? joyOp : joyOp * 0.5f;
		Draw.disc(g, joyCx, joyCy, joyR, Draw.alpha(0x1E2230, base * 0.6f));
		Draw.ring(g, joyCx, joyCy, joyR, Draw.alpha(sprint ? 0xFFD54F : 0xFFFFFF, base));
		float kx = joyCx + moveX * joyR, ky = joyCy - moveY * joyR;
		Draw.disc(g, kx, ky, joyR * 0.42f, Draw.alpha(sprint ? 0xFFD54F : 0xDDE3F0, Math.min(1f, base + 0.2f)));
		if (sprint) Draw.smallLabel(g, "SPRINT", joyCx, joyCy + joyR + 6, Draw.alpha(0xFFD54F, 1f));

		renderControls(g, op);

		if (usesMouseFallback() && dev.wynnmobile.Platform.isAndroid()) renderSingleTouchWarning(g, w);
	}

	/** Big, readable banner: without multi-touch only one finger works at a time. */
	private static void renderSingleTouchWarning(GuiGraphics g, float w) {
		var font = Minecraft.getInstance().font;
		String why = ProxyClient.lastProblem != null ? ProxyClient.lastProblem : "Multi-touch is not connected.";
		var lines = font.split(net.minecraft.network.chat.Component.literal(why), (int) Math.min(w - 40, 360));
		int boxW = (int) Math.min(w - 30, 370), lineH = 10;
		int boxH = 16 + lines.size() * lineH + 4;
		int x0 = (int) (w / 2 - boxW / 2), y0 = (int) (unit * 1.5f);
		g.fill(x0, y0, x0 + boxW, y0 + boxH, 0xC0300000);
		dev.wynnmobile.control.Draw.outline(g, x0, y0, boxW, boxH, 0xFFFF5252);
		g.drawCenteredString(font, "SINGLE-TOUCH MODE: only one finger works at a time", (int) (w / 2), y0 + 4, 0xFFFFD54F);
		int y = y0 + 16;
		for (var line : lines) {
			g.drawString(font, line, x0 + 6, y, 0xFFFFFFFF, false);
			y += lineH;
		}
	}

	public static void renderControls(GuiGraphics g, float opacity) {
		for (Control c : controls()) {
			if (c.isVisible()) c.draw(g, c.placement != null && c.placement.opacity >= 0 ? c.placement.opacity : opacity);
		}
	}
}
