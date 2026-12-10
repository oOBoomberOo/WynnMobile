package dev.wynnmobile.gui;

import dev.wynnmobile.Platform;
import dev.wynnmobile.WynnMobile;
import dev.wynnmobile.camera.ActionCamera;
import dev.wynnmobile.config.WMConfig;
import dev.wynnmobile.control.TouchHud;
import dev.wynnmobile.gyro.GyroAim;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The settings app: a tab bar on the left, a scrolling list of clearly labelled options on the
 * right. Everything is drawn by hand so it is large, touch friendly and explains itself.
 */
public class SettingsScreen extends WMScreen {
	private static int lastTab;

	private final Screen parent;
	private final List<Tab> tabs = new ArrayList<>();
	private int tab;
	private float scroll, maxScroll;
	// layout
	private int sideW, headerH, contentX, contentY, contentW, contentH;
	// touch state
	private double pressX, pressY, lastDragY;
	private boolean pressing, scrolling;
	private Rows.Row pressedRow;
	private Rows.Slider draggingSlider;

	public SettingsScreen(Screen parent) {
		super(Component.literal("WynnMobile settings"));
		this.parent = parent;
		this.tab = lastTab;
		buildTabs();
	}

	// ------------------------------------------------------------------ content

	private void buildTabs() {
		WMConfig c = WMConfig.get();

		Tab camera = tab("Camera", Theme.ICON_CAMERA);
		camera.rows.add(new CameraPicker());
		camera.rows.add(new Rows.Header("Action camera"));
		camera.rows.add(new Rows.Slider("Distance", "How far behind you the camera sits. Capped at normal third-person distance (4 blocks); walls pull it closer.",
			2f, ActionCamera.MAX_DISTANCE, 0.5f, () -> c.actionDistance, v -> c.actionDistance = v, v -> String.format("%.1f blocks", v)));
		camera.rows.add(new Rows.Slider("Height angle", "How steeply the camera looks down at you.",
			15f, 75f, 5f, () -> c.actionPitch, v -> c.actionPitch = v, v -> Math.round(v) + "°"));
		camera.rows.add(new Rows.Header("Looking around"));
		camera.rows.add(new Rows.Slider("Look speed", "How fast the view turns when you drag on the right side of the screen.",
			0.1f, 2f, 0.05f, () -> c.lookSensitivity, v -> c.lookSensitivity = v, v -> Math.round(v * 100) + "%"));
		camera.rows.add(new Rows.Toggle("Invert look up/down", "Drag down to look up, like a flight stick.", () -> c.invertY, v -> c.invertY = v));

		Tab controls = tab("Controls", Theme.ICON_CONTROLS);
		controls.rows.add(new Rows.Header("Movement"));
		controls.rows.add(new Rows.Choice("Joystick area", "Where a thumb starts the joystick. Taps outside it reach the world (tap to face).",
			new String[] {"Small", "Medium", "Large"}, () -> c.joystickZoneWidth < 0.35f ? 0 : c.joystickZoneWidth < 0.45f ? 1 : 2, i -> {
				float[][] z = {{0.3f, 0.45f}, {0.4f, 0.6f}, {0.5f, 0.8f}};
				c.joystickZoneWidth = z[i][0];
				c.joystickZoneHeight = z[i][1];
			}));
		controls.rows.add(new Rows.Slider("Sprint push", "Push the joystick this far out to sprint.",
			0.6f, 1f, 0.05f, () -> c.sprintThreshold, v -> c.sprintThreshold = v, v -> Math.round(v * 100) + "%"));
		controls.rows.add(new Rows.Header("Buttons"));
		controls.rows.add(new Rows.Choice("Next (dialogue) button", "Show the Next button only while an NPC is talking, or all the time.",
			new String[] {"In dialogue", "Always"}, () -> c.nextOnlyInDialogue ? 0 : 1, i -> c.nextOnlyInDialogue = i == 0));
		controls.rows.add(new Rows.Toggle("Vibration", "A short buzz when a button is pressed.", () -> c.haptics, v -> c.haptics = v));
		controls.rows.add(new Rows.Header("Inventories"));
		controls.rows.add(new Rows.Slider("Hold to pick up", "In menus a tap only selects an item and shows its tooltip. Hold this long to pick it up.",
			0.2f, 0.8f, 0.05f, () -> c.inventoryHoldMs / 1000f, v -> c.inventoryHoldMs = Math.round(v * 1000), v -> String.format(java.util.Locale.ROOT, "%.2f s", v)));

		Tab combat = tab("Combat", Theme.ICON_COMBAT);
		combat.rows.add(new Rows.Choice("Class", "Archers attack with right click and use inverted spell combos. Auto reads your weapon.",
			new String[] {"Auto", "Archer", "Other"}, () -> c.classMode.ordinal(), i -> c.classMode = WMConfig.ClassMode.values()[i]));
		combat.rows.add(new Rows.Header("Attack button"));
		combat.rows.add(new Rows.Toggle("Hold to keep attacking", "Holding Attack still repeats your melee attack (allowed by the Wynncraft rules). Tap = one attack, drag = aim.",
			() -> c.holdToRepeatAttack, v -> c.holdToRepeatAttack = v));
		combat.rows.add(new Rows.Slider("Repeat speed", "Time between repeated attacks while held.",
			2f, 20f, 1f, () -> (float) c.attackRepeatTicks, v -> c.attackRepeatTicks = Math.round(v),
			v -> String.format("%.2fs", Math.round(v) / 20f)).enabledWhen(() -> c.holdToRepeatAttack));
		combat.rows.add(new Rows.Slider("Aim speed on Attack", "How fast dragging on the Attack button turns the view.",
			0.2f, 1.5f, 0.05f, () -> c.attackAimSensitivity, v -> c.attackAimSensitivity = v, v -> Math.round(v * 100) + "%"));
		combat.rows.add(new Rows.Header("Spells"));
		combat.rows.add(new Rows.Slider("Click gap", "Time between the three clicks of a spell. Raise it if spells fail on a laggy connection. One press always casts exactly one spell.",
			50f, 300f, 10f, () -> (float) c.leftClickDelayMs, v -> {
				c.leftClickDelayMs = Math.round(v);
				c.rightClickDelayMs = Math.round(v);
			}, v -> Math.round(v) + " ms"));

		Tab aim = tab("Aim & Gyro", Theme.ICON_AIM);
		aim.rows.add(new Rows.Choice("Gyro aiming", "Turn or tilt the phone to aim, like a controller. In Action camera it turns your character (left/right and up/down) while the camera stays put." + gyroStatus(),
			new String[] {"Off", "When aiming", "Always"}, () -> !c.gyroEnabled ? 0 : c.gyroOnlyWhileAiming ? 1 : 2, i -> {
				c.gyroEnabled = i > 0;
				c.gyroOnlyWhileAiming = i == 1;
			}));
		aim.rows.add(new Rows.Slider("Gyro speed", "100% feels exactly like Amethyst's own gyro. Like Amethyst's, it also follows the game's Mouse Sensitivity.",
			0.2f, 3f, 0.05f, () -> c.gyroScale, v -> c.gyroScale = v, v -> Math.round(v * 100) + "%").enabledWhen(() -> c.gyroEnabled));
		aim.rows.add(new Rows.Toggle("Invert gyro left/right", null, () -> c.gyroInvertX, v -> c.gyroInvertX = v).enabledWhen(() -> c.gyroEnabled));
		aim.rows.add(new Rows.Toggle("Invert gyro up/down", null, () -> c.gyroInvertY, v -> c.gyroInvertY = v).enabledWhen(() -> c.gyroEnabled));
		aim.rows.add(new Rows.Action("Calibrate gyro", "Only needed on phones without Android's fused orientation sensor. If the view creeps while the phone is still: tap, then hold it still for 2 seconds.",
			"Calibrate", () -> {
				GyroAim.calibrateNow();
				onClose();
				dev.wynnmobile.MC.setScreen(null);
			}).enabledWhen(() -> c.gyroEnabled && Platform.isAndroid() && !GyroAim.usesRotationSensor() && minecraft != null && minecraft.player != null));
		aim.rows.add(new Rows.Action("Record gyro test", "For troubleshooting: tap, then for 10 seconds turn the phone left and right, then tilt it up and down. Saves a file in the game folder to send to the developer.",
			"Record", () -> {
				GyroAim.onRecordingSaved = path -> {
					var p = net.minecraft.client.Minecraft.getInstance().player;
					if (p != null) p.displayClientMessage(Component.literal("\u00a7eGyro recording saved: \u00a7f" + path)/*?if <26.1 {*/, false/*?}*/);
				};
				GyroAim.startRecording(10);
				onClose();
				dev.wynnmobile.MC.setScreen(null);
			}).enabledWhen(() -> c.gyroEnabled && minecraft != null && minecraft.player != null));
		aim.rows.add(new Rows.Header("Feedback"));
		aim.rows.add(new Rows.Toggle("Outline mob in aim", "A red outline on the mob your crosshair is on. Stops at blocks, never moves your aim.",
			() -> c.aimOutline, v -> c.aimOutline = v));

		Tab buttons = tab("Buttons", Theme.ICON_BUTTONS);
		buttons.rows.add(new ButtonPreview());
		buttons.rows.add(new Rows.Slider("Button size", "Size of every on-screen button.",
			0.5f, 2f, 0.05f, () -> c.scale, v -> c.scale = v, v -> Math.round(v * 100) + "%"));
		buttons.rows.add(new Rows.Slider("Button opacity", "How solid the buttons look. Single buttons can override this in the layout editor.",
			0.1f, 1f, 0.05f, () -> c.opacity, v -> c.opacity = v, v -> Math.round(v * 100) + "%"));
		buttons.rows.add(new Rows.Action("Edit layout", "Drag buttons to move them. Select one to resize it, change its opacity or hide it.",
			"Open editor", () -> {
				WMConfig.save();
				dev.wynnmobile.MC.setScreen(new LayoutEditorScreen(this));
			}));
		buttons.rows.add(new Rows.Action("Reset layout", "Put every button back in its default place, size and opacity.",
			"Reset", () -> {
				TouchHud.resetLayout();
				WMConfig.save();
			}));

		Tab fair = tab("Fair play", Theme.ICON_FAIR);
		fair.rows.add(new Rows.Text("WynnMobile only changes how you give input. It is built to follow the Wynncraft Game Rules:", Theme.TEXT));
		fair.rows.add(new Rows.Text("• One spell button press casts exactly one spell. Spells never loop or repeat.", Theme.SUBTLE));
		fair.rows.add(new Rows.Text("• Only melee repeats while you hold Attack, which the rules allow.", Theme.SUBTLE));
		fair.rows.add(new Rows.Text("• No auto-aim and no targeting: your character only turns where you drag, run, tilt or tap.", Theme.SUBTLE));
		fair.rows.add(new Rows.Text("• The Action camera is never further than normal third person and walls block it.", Theme.SUBTLE));
		fair.rows.add(new Rows.Text("• The aim outline only marks what your crosshair already touches and stops at blocks.", Theme.SUBTLE));
		fair.rows.add(new Rows.Text("Not made by or affiliated with Wynncraft. If unsure, ask Wynncraft staff.", Theme.FAINT));
		fair.rows.add(new Rows.Header("About"));
		String version = FabricLoader.getInstance().getModContainer("wynnmobile").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
		fair.rows.add(new Rows.Text("WynnMobile " + version + ". Press F8 on a keyboard to turn the touch controls on or off.", Theme.SUBTLE));
	}

	private static String gyroStatus() {
		float hz = GyroAim.rateHz();
		if (hz <= 0) return "";
		return " Sensor: " + Math.round(hz) + " updates/s" + (GyroAim.usesRotationSensor() ? " (fused orientation)." : " (raw gyroscope).");
	}

	private Tab tab(String name, int icon) {
		Tab t = new Tab(name, icon);
		tabs.add(t);
		return t;
	}

	private static final class Tab {
		final String name;
		final int icon;
		final List<Rows.Row> rows = new ArrayList<>();

		Tab(String name, int icon) {
			this.name = name;
			this.icon = icon;
		}
	}

	// ------------------------------------------------------------------ layout

	private final long openedAt = System.currentTimeMillis();

	@Override
	protected void init() {
		headerH = 26;
		sideW = Math.max(84, Math.min(118, width / 5));
		contentX = sideW + 8;
		contentY = headerH + 4;
		contentW = width - contentX - 8;
		contentH = height - contentY - 4;
		tab = Math.max(0, Math.min(tabs.size() - 1, tab));
	}

	private int doneX() { return width - 62; }

	// ------------------------------------------------------------------ render

	@Override
	protected void drawBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		g.fill(0, 0, width, height, 0xF20B0D12);
	}

	@Override
	protected void drawScreen(GuiGraphics g, int mouseX, int mouseY, float partial) {
		drawWidgets(g, mouseX, mouseY, partial);
		// header
		g.fill(0, 0, width, headerH, Theme.HEADER);
		g.fill(0, headerH - 1, width, headerH, Theme.LINE);
		g.drawString(font, "WynnMobile", 10, 9, Theme.TEXT, false);
		g.drawString(font, "Settings", 10 + font.width("WynnMobile") + 6, 9, Theme.FAINT, false);
		renderStatusPill(g);
		Theme.button(g, font, doneX(), 4, 54, 18, "Done", true, true, mouseX, mouseY);

		// sidebar
		g.fill(0, headerH, sideW, height, Theme.SIDEBAR);
		int ty = headerH + 6;
		for (int i = 0; i < tabs.size(); i++) {
			Tab t = tabs.get(i);
			boolean sel = i == tab;
			boolean hover = mouseX < sideW && mouseY >= ty && mouseY < ty + 26;
			if (sel) {
				g.fill(4, ty, sideW - 4, ty + 26, Theme.TAB_SELECTED);
				g.fill(4, ty + 4, 6, ty + 22, Theme.ACCENT);
			} else if (hover) {
				g.fill(4, ty, sideW - 4, ty + 26, Theme.TAB_HOVER);
			}
			Theme.icon(g, t.icon, 18, ty + 13, sel ? Theme.ACCENT : Theme.SUBTLE);
			g.drawString(font, t.name, 30, ty + 9, sel ? Theme.TEXT : Theme.SUBTLE, false);
			ty += 28;
		}

		// content
		List<Rows.Row> rows = tabs.get(tab).rows;
		int total = 0;
		for (Rows.Row r : rows) total += r.height(contentW) + 4;
		maxScroll = Math.max(0, total - contentH + 6);
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		g.enableScissor(contentX - 2, contentY, contentX + contentW + 2, contentY + contentH);
		int y = contentY + 2 - Math.round(scroll);
		Rows.Ctx ctx = new Rows.Ctx(font, mouseX, mouseY, contentY, contentY + contentH);
		for (Rows.Row r : rows) {
			int h = r.height(contentW);
			r.place(contentX, y, contentW, h);
			if (y + h >= contentY && y <= contentY + contentH) r.render(g, ctx);
			y += h + 4;
		}
		g.disableScissor();
		// scrollbar
		if (maxScroll > 0) {
			int barH = Math.max(20, contentH * contentH / (contentH + Math.round(maxScroll)));
			int barY = contentY + Math.round((contentH - barH) * (scroll / maxScroll));
			g.fill(width - 5, contentY, width - 3, contentY + contentH, 0x22FFFFFF);
			g.fill(width - 5, barY, width - 3, barY + barH, 0x88FFFFFF);
		}
	}

	private void renderStatusPill(GuiGraphics g) {
		var proxy = WynnMobile.proxy();
		boolean mt = proxy != null && proxy.isConnected();
		String s;
		int color;
		if (mt) {
			s = "Multi-touch on";
			color = 0xFF66BB6A;
		} else if (Platform.isAndroid()) {
			s = "Single-touch only";
			color = 0xFFEF5350;
		} else {
			s = "Desktop";
			color = 0xFF9E9E9E;
		}
		int w = font.width(s) + 18, x = doneX() - w - 8;
		g.fill(x, 6, x + w, 20, 0x30FFFFFF);
		g.fill(x + 5, 11, x + 9, 15, color);
		g.drawString(font, s, x + 13, 9, Theme.SUBTLE, false);
	}

	// ------------------------------------------------------------------ input

	@Override
	protected boolean onClick(double mx, double my, int button) {
		if (System.currentTimeMillis() - openedAt < 300) return true; // the touch that opened this menu
		if (Theme.inside(mx, my, doneX(), 4, 54, 18)) {
			onClose();
			return true;
		}
		if (mx < sideW && my > headerH) {
			int i = (int) ((my - headerH - 6) / 28);
			if (i >= 0 && i < tabs.size() && i != tab) {
				tab = i;
				lastTab = i;
				scroll = 0;
			}
			return true;
		}
		if (mx >= contentX && my >= contentY && my <= contentY + contentH) {
			pressing = true;
			scrolling = false;
			pressX = mx;
			pressY = my;
			lastDragY = my;
			pressedRow = null;
			for (Rows.Row r : tabs.get(tab).rows) {
				if (r.contains(mx, my)) {
					pressedRow = r;
					break;
				}
			}
			if (pressedRow instanceof Rows.Slider s && s.isEnabled() && s.onTrack(mx, my)) {
				draggingSlider = s;
				s.dragTo(mx);
			}
			return true;
		}
		return false;
	}

	@Override
	protected boolean onDrag(double ex, double ey, int button, double dx, double dy) {
		if (draggingSlider != null) {
			draggingSlider.dragTo(ex);
			return true;
		}
		if (pressing) {
			if (!scrolling && Math.abs(ey - pressY) > 5) scrolling = true;
			if (scrolling) {
				scroll -= (float) (ey - lastDragY);
				scroll = Math.max(0, Math.min(maxScroll, scroll));
			}
			lastDragY = ey;
			return true;
		}
		return false;
	}

	@Override
	protected boolean onRelease(double ex, double ey, int button) {
		if (draggingSlider != null) {
			draggingSlider = null;
			pressing = false;
			return true;
		}
		if (pressing) {
			pressing = false;
			if (!scrolling && pressedRow != null && pressedRow.contains(ex, ey)) pressedRow.click(ex, ey);
			pressedRow = null;
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		scroll -= (float) (sy * 24);
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		return true;
	}

	@Override
	public void onClose() {
		WMConfig.save();
		TouchHud.resetLayoutCache();
		dev.wynnmobile.MC.setScreen(parent);
	}
}
