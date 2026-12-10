package dev.wynnmobile.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.wynnmobile.WynnMobile;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/** All user settings, saved as config/wynnmobile.json. */
public final class WMConfig {
	public enum Mode { AUTO, ON, OFF }
	public enum CameraMode { FREE, ACTION }
	public enum ClassMode { AUTO, ARCHER, OTHER }

	/** AUTO enables touch controls only on Android launchers. */
	public Mode touchMode = Mode.AUTO;
	public CameraMode cameraMode = CameraMode.FREE;
	/** Degrees of camera turn per GUI pixel dragged. */
	public float lookSensitivity = 0.55f;
	/** Multiplier for camera drag that starts on the attack button. */
	public float attackAimSensitivity = 0.6f;
	public boolean invertY = false;
	/** Capped at vanilla third-person distance (4 blocks); walls pull it in like F5. */
	public float actionDistance = 4.0f;
	public float actionPitch = 42f;
	/** Pitch the character aims at in Action camera when you have not tapped a target. */
	public float actionAimPitch = 8f;
	public int leftClickDelayMs = 100;
	public int rightClickDelayMs = 100;
	public ClassMode classMode = ClassMode.AUTO;
	/** Holding Attack keeps swinging (allowed by Wynncraft rule 2). */
	public boolean holdToRepeatAttack = true;
	public int attackRepeatTicks = 4;
	public boolean haptics = true;
	/** Tap the dialogue box to continue (one Shift) and tap a choice to pick it (its number key). */
	public boolean tapDialogue = true;
	/** Tapping a pouch in a menu shows Open (and Sell all) bubbles. */
	public boolean pouchQuickActions = true;
	/** Two fingers held together and dragged scroll, like a trackpad. */
	public boolean twoFingerScroll = true;
	/** Wynncraft's character selection and creation get their own controls instead of the combat HUD. */
	public boolean characterScreenControls = true;
	/** Controller-style gyro aiming (Android only). */
	public boolean gyroEnabled = true;
	/** Only use the gyro while a finger is on Attack, a spell or the look area. */
	public boolean gyroOnlyWhileAiming = false;
	/** Gyro speed relative to Amethyst's own gyro (1.0 = identical, including the game's Mouse Sensitivity). */
	public float gyroScale = 1.0f;
	public boolean gyroInvertX = false;
	public boolean gyroInvertY = false;
	/** Outline the mob that is directly in your aim (blocked by walls, like the crosshair). */
	public boolean aimOutline = true;
	public float aimOutlineRange = 32f;
	public float opacity = 0.65f;
	public float scale = 1.0f;
	/** Push the joystick past this fraction of its radius to sprint. */
	public float sprintThreshold = 0.9f;
	/** The floating joystick only starts inside this bottom-left area (fractions of the screen). */
	public float joystickZoneWidth = 0.4f;
	public float joystickZoneHeight = 0.6f;
	/** How long to hold an item in a menu before its tooltip shows instead of clicking it. */
	public int inventoryHoldMs = 350;
	public Map<String, Placement> layout = new LinkedHashMap<>();

	/** Centre (fractions of screen) and size (multiplier) of one control. */
	public static final class Placement {
		public float x, y, size = 1f;
		public boolean hidden;
		/** Per-button opacity, or below 0 to follow the global setting. */
		public float opacity = -1f;

		public Placement() {}

		public Placement(float x, float y, float size) {
			this.x = x;
			this.y = y;
			this.size = size;
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static WMConfig instance;

	public static WMConfig get() {
		if (instance == null) load();
		return instance;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("wynnmobile.json");
	}

	public static void load() {
		Path p = path();
		if (Files.exists(p)) {
			try (Reader r = Files.newBufferedReader(p)) {
				instance = GSON.fromJson(r, WMConfig.class);
			} catch (Exception e) {
				WynnMobile.LOGGER.warn("Could not read {}, using defaults: {}", p, e.toString());
			}
		}
		if (instance == null) instance = new WMConfig();
		if (instance.layout == null) instance.layout = new LinkedHashMap<>();
		// Keep hand-edited or older values inside the fair-play limits.
		instance.actionDistance = Math.max(2f, Math.min(4f, instance.actionDistance));
		instance.aimOutlineRange = Math.max(4f, Math.min(32f, instance.aimOutlineRange));
		instance.actionPitch = Math.max(15f, Math.min(75f, instance.actionPitch));
		instance.attackRepeatTicks = Math.max(2, Math.min(20, instance.attackRepeatTicks));
		instance.leftClickDelayMs = Math.max(50, Math.min(300, instance.leftClickDelayMs));
		instance.rightClickDelayMs = Math.max(50, Math.min(300, instance.rightClickDelayMs));
		if (instance.inventoryHoldMs == 0) instance.inventoryHoldMs = 350;
		instance.inventoryHoldMs = Math.max(200, Math.min(800, instance.inventoryHoldMs));
	}

	public static void save() {
		try {
			Files.createDirectories(path().getParent());
			try (Writer w = Files.newBufferedWriter(path())) {
				GSON.toJson(get(), w);
			}
		} catch (Exception e) {
			WynnMobile.LOGGER.warn("Could not save config: {}", e.toString());
		}
	}

	public Placement placement(String id, Placement def) {
		Placement p = layout.get(id);
		if (p == null) {
			p = new Placement(def.x, def.y, def.size);
			layout.put(id, p);
		}
		return p;
	}
}
