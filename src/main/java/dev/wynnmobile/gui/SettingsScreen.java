package dev.wynnmobile.gui;

import dev.wynnmobile.config.WMConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Touch-friendly settings: big buttons, values changed with - / + instead of fiddly sliders. */
public class SettingsScreen extends Screen {
	private final Screen parent;
	private final List<Runnable> refreshers = new ArrayList<>();

	public SettingsScreen(Screen parent) {
		super(Component.literal("WynnMobile settings"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		refreshers.clear();
		WMConfig c = WMConfig.get();
		int colW = Math.min(200, (width - 30) / 2);
		int left = width / 2 - colW - 5, right = width / 2 + 5;
		int y = 22, row = 22;

		cycle(left, y, colW, () -> "Touch controls: " + c.touchMode, () -> c.touchMode = next(c.touchMode));
		cycle(right, y, colW, () -> "Camera: " + (c.cameraMode == WMConfig.CameraMode.ACTION ? "Action (fixed)" : "Free (drag)"),
			() -> c.cameraMode = next(c.cameraMode));
		y += row;
		number(left, y, colW, () -> String.format("Look speed: %.2f", c.lookSensitivity), d -> c.lookSensitivity = clamp(c.lookSensitivity + d * 0.05f, 0.1f, 2f));
		cycle(right, y, colW, () -> "Invert look Y: " + (c.invertY ? "on" : "off"), () -> c.invertY = !c.invertY);
		y += row;
		number(left, y, colW, () -> String.format("Button size: %d%%", Math.round(c.scale * 100)), d -> c.scale = clamp(c.scale + d * 0.05f, 0.5f, 2f));
		number(right, y, colW, () -> String.format("Button opacity: %d%%", Math.round(c.opacity * 100)), d -> c.opacity = clamp(c.opacity + d * 0.05f, 0.1f, 1f));
		y += row;
		cycle(left, y, colW, () -> "Class: " + c.classMode, () -> c.classMode = next(c.classMode));
		number(right, y, colW, () -> "Spell click gap: " + c.leftClickDelayMs + "ms", d -> {
			c.leftClickDelayMs = (int) clamp(c.leftClickDelayMs + d * 10, 50, 300);
			c.rightClickDelayMs = c.leftClickDelayMs;
		});
		y += row;
		// Holding Attack repeats it (allowed); "+" past 20 ticks turns repeating off.
		number(left, y, colW, () -> c.holdToRepeatAttack ? "Hold attack: every " + c.attackRepeatTicks + " ticks" : "Hold attack: no repeat", d -> {
			if (!c.holdToRepeatAttack) {
				if (d < 0) { c.holdToRepeatAttack = true; c.attackRepeatTicks = 20; }
			} else if (d > 0 && c.attackRepeatTicks >= 20) {
				c.holdToRepeatAttack = false;
			} else {
				c.attackRepeatTicks = (int) clamp(c.attackRepeatTicks + d, 2, 20);
			}
		});
		cycle(right, y, colW, () -> "Next button: " + (c.nextOnlyInDialogue ? "only in dialogue" : "always"), () -> c.nextOnlyInDialogue = !c.nextOnlyInDialogue);
		y += row;
		number(left, y, colW, () -> String.format("Action cam distance: %.1f", c.actionDistance), d -> c.actionDistance = clamp(c.actionDistance + d * 0.5f, 2f, dev.wynnmobile.camera.ActionCamera.MAX_DISTANCE));
		cycle(right, y, colW, () -> "Vibration: " + (c.haptics ? "on" : "off"), () -> c.haptics = !c.haptics);
		y += row;
		cycle(left, y, colW, () -> "Gyro aim: " + (!c.gyroEnabled ? "off" : c.gyroOnlyWhileAiming ? "while aiming" : "always"), () -> {
			if (!c.gyroEnabled) { c.gyroEnabled = true; c.gyroOnlyWhileAiming = false; }
			else if (!c.gyroOnlyWhileAiming) c.gyroOnlyWhileAiming = true;
			else c.gyroEnabled = false;
		});
		number(right, y, colW, () -> String.format("Gyro speed: %.1f", c.gyroSensitivity), d -> c.gyroSensitivity = clamp(c.gyroSensitivity + d * 0.1f, 0.2f, 5f));
		y += row;
		cycle(left, y, colW, () -> "Gyro invert X/Y: " + (c.gyroInvertX ? "X" : "-") + (c.gyroInvertY ? "Y" : "-"), () -> {
			// cycles none -> X -> Y -> XY
			int v = (c.gyroInvertX ? 1 : 0) + (c.gyroInvertY ? 2 : 0);
			v = (v + 1) % 4;
			c.gyroInvertX = (v & 1) != 0;
			c.gyroInvertY = (v & 2) != 0;
		});
		cycle(right, y, colW, () -> "Outline mob in aim: " + (c.aimOutline ? "on" : "off"), () -> c.aimOutline = !c.aimOutline);
		y += row;
		cycle(left, y, colW, () -> "Joystick area: " + (c.joystickZoneWidth < 0.35f ? "small" : c.joystickZoneWidth < 0.45f ? "medium" : "large"), () -> {
			if (c.joystickZoneWidth < 0.35f) { c.joystickZoneWidth = 0.4f; c.joystickZoneHeight = 0.6f; }
			else if (c.joystickZoneWidth < 0.45f) { c.joystickZoneWidth = 0.5f; c.joystickZoneHeight = 0.8f; }
			else { c.joystickZoneWidth = 0.3f; c.joystickZoneHeight = 0.45f; }
		});
		addRenderableWidget(Button.builder(Component.literal("Calibrate gyro (hold still)"), b -> {
			// Calibration runs in game, where the gyro is read; the HUD shows a "hold still" note.
			WMConfig.save();
			dev.wynnmobile.control.TouchHud.resetLayoutCache();
			dev.wynnmobile.gyro.GyroAim.calibrateNow();
			minecraft.setScreen(null);
		}).bounds(right, y, colW, 20).build());
		y += row + 6;

		addRenderableWidget(Button.builder(Component.literal("Edit button layout"), b -> minecraft.setScreen(new LayoutEditorScreen(this)))
			.bounds(left, y, colW, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(right, y, colW, 20).build());
	}

	private void cycle(int x, int y, int w, Supplier<String> label, Runnable action) {
		Button b = Button.builder(Component.literal(label.get()), btn -> {
			action.run();
			btn.setMessage(Component.literal(label.get()));
		}).bounds(x, y, w, 20).build();
		addRenderableWidget(b);
	}

	private void number(int x, int y, int w, Supplier<String> label, Consumer<Integer> change) {
		Button text = Button.builder(Component.literal(label.get()), btn -> {}).bounds(x + 24, y, w - 48, 20).build();
		text.active = false;
		addRenderableWidget(Button.builder(Component.literal("-"), btn -> {
			change.accept(-1);
			text.setMessage(Component.literal(label.get()));
		}).bounds(x, y, 22, 20).build());
		addRenderableWidget(text);
		addRenderableWidget(Button.builder(Component.literal("+"), btn -> {
			change.accept(1);
			text.setMessage(Component.literal(label.get()));
		}).bounds(x + w - 22, y, 22, 20).build());
	}

	private static float clamp(float v, float lo, float hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	private static <E extends Enum<E>> E next(E e) {
		E[] all = e.getDeclaringClass().getEnumConstants();
		return all[(e.ordinal() + 1) % all.length];
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		g.drawCenteredString(font, title, width / 2, 6, 0xFFFFFFFF);
		var proxy = dev.wynnmobile.WynnMobile.proxy();
		boolean mt = proxy != null && proxy.isConnected();
		String status = mt ? "\u00a7aMulti-touch: connected" : dev.wynnmobile.Platform.isAndroid() ? "\u00a7cMulti-touch: NOT connected (single-touch mode)" : "\u00a77Multi-touch: not on Android";
		g.drawCenteredString(font, status, width / 2, height - 12, 0xFFFFFFFF);
	}

	@Override
	public void onClose() {
		WMConfig.save();
		dev.wynnmobile.control.TouchHud.resetLayoutCache();
		minecraft.setScreen(parent);
	}
}
