package dev.wynnmobile.gyro;

import dev.wynnmobile.NativeLibs;
import dev.wynnmobile.Platform;
import dev.wynnmobile.WynnMobile;
import dev.wynnmobile.config.WMConfig;

/**
 * Controller-style gyro aiming. Turning the phone turns the camera, for small precise
 * corrections on top of thumb dragging. Works in any phone orientation: yaw is measured around
 * real-world "up" (from the accelerometer) and pitch around the screen's horizontal axis.
 * It is pure player input, so it adds no automation.
 */
public final class GyroAim {
	private static final int MAX = 256;
	private static final float[] values = new float[MAX * 4];
	private static final long[] times = new long[MAX];
	private static final float DEADZONE = 0.015f; // rad/s, hides sensor drift

	private enum State { UNTRIED, RUNNING, STOPPED, UNAVAILABLE }

	private static State state = State.UNTRIED;
	private static float ux, uy, uz; // smoothed "up" in device coordinates
	private static boolean haveUp;
	private static long lastGyroTs;
	private static float pendingYaw, pendingPitch;

	private GyroAim() {}

	public static boolean isAvailable() {
		return state == State.RUNNING || state == State.STOPPED;
	}

	/** Starts or stops the sensor depending on whether gyro aiming applies right now. */
	public static void setWanted(boolean wanted) {
		if (wanted) {
			if (state == State.UNAVAILABLE) return;
			if (state == State.RUNNING) return;
			if (state == State.UNTRIED && (!Platform.isAndroid() || !NativeLibs.load("wmgyro"))) {
				state = State.UNAVAILABLE;
				return;
			}
			int r;
			try {
				r = NativeGyro.start0(5000);
			} catch (Throwable t) {
				r = -100;
			}
			if (r == 1) {
				state = State.RUNNING;
				lastGyroTs = 0;
				pendingYaw = pendingPitch = 0;
				WynnMobile.LOGGER.info("Gyro aiming ready");
			} else {
				state = State.UNAVAILABLE;
				WynnMobile.LOGGER.info("Gyro aiming unavailable (code {})", r);
			}
		} else if (state == State.RUNNING) {
			NativeGyro.stop0();
			state = State.STOPPED;
		}
	}

	/** Drains sensor events and returns {yawDegrees, pitchDegrees} to add to the camera. */
	public static float[] poll() {
		if (state != State.RUNNING) return null;
		int n = NativeGyro.read0(values, times, MAX);
		for (int i = 0; i < n; i++) feed((int) values[i * 4], values[i * 4 + 1], values[i * 4 + 2], values[i * 4 + 3], times[i]);
		WMConfig cfg = WMConfig.get();
		float s = cfg.gyroSensitivity;
		float[] out = {pendingYaw * s * (cfg.gyroInvertX ? -1 : 1), pendingPitch * s * (cfg.gyroInvertY ? -1 : 1)};
		pendingYaw = pendingPitch = 0;
		return out;
	}

	/** Visible for tests. Feeds one raw sensor event. */
	static void feed(int kind, float x, float y, float z, long ts) {
		if (kind == 2) {
			float len = (float) Math.sqrt(x * x + y * y + z * z);
			if (len < 1e-3f) return;
			x /= len; y /= len; z /= len;
			if (!haveUp) {
				ux = x; uy = y; uz = z;
				haveUp = true;
			} else {
				float a = 0.1f;
				ux += (x - ux) * a; uy += (y - uy) * a; uz += (z - uz) * a;
			}
			return;
		}
		if (kind != 1) return;
		if (lastGyroTs == 0 || !haveUp) {
			lastGyroTs = ts;
			return;
		}
		float dt = (ts - lastGyroTs) / 1e9f;
		lastGyroTs = ts;
		if (dt <= 0 || dt > 0.1f) return;
		float ul = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
		float nx = ux / ul, ny = uy / ul, nz = uz / ul;
		// Yaw: rotation about world up. Counter-clockwise from above (positive) = turning left.
		float yawRate = x * nx + y * ny + z * nz;
		// Pitch: rotation about the screen's right axis = up x screenNormal = (uy, -ux, 0).
		float rl = (float) Math.sqrt(nx * nx + ny * ny);
		float pitchRate = 0;
		if (rl > 0.25f) pitchRate = (x * ny - y * nx) / rl; // positive tips the view upward
		if (Math.abs(yawRate) < DEADZONE) yawRate = 0;
		if (Math.abs(pitchRate) < DEADZONE) pitchRate = 0;
		float deg = (float) Math.toDegrees(dt);
		pendingYaw += -yawRate * deg;   // Minecraft yaw grows when turning right
		pendingPitch += -pitchRate * deg; // Minecraft pitch grows when looking down
	}

	/** Visible for tests. */
	static void resetForTest() {
		haveUp = false;
		lastGyroTs = 0;
		pendingYaw = pendingPitch = 0;
		state = State.RUNNING;
	}

	static float[] takePendingForTest() {
		float[] r = {pendingYaw, pendingPitch};
		pendingYaw = pendingPitch = 0;
		return r;
	}
}
