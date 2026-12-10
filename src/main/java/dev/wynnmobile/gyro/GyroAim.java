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
				haveQ = false; // no jump from an old orientation
				accYaw = accPitch = prevYaw = prevPitch = 0;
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
		float s = cfg.gyroSpeed;
		float yaw = Math.max(-30, Math.min(30, pendingYaw)), pitch = Math.max(-30, Math.min(30, pendingPitch));
		float[] out = {yaw * s * (cfg.gyroInvertX ? -1 : 1), pitch * s * (cfg.gyroInvertY ? -1 : 1)};
		pendingYaw = pendingPitch = 0;
		return out;
	}

	// ---- filtering. All rates in rad/s, device axes. ----
	/** Below this (after bias removal) the gyro is ignored: hand tremor and sensor noise. */
	private static final float DEAD = 0.03f;
	/** Between DEAD and FULL the response ramps up smoothly instead of switching on. */
	private static final float FULL = 0.09f;
	/** Slow turns below this are averaged over a few samples to remove jitter. */
	private static final float SMOOTH_BELOW = 0.35f;
	/** Faster than this is treated as a jerk and capped (about 230 degrees per second). */
	private static final float MAX_RATE = 4.0f;
	/** Auto-calibration: the phone counts as still when readings stay this close for STILL_NS. */
	private static final float STILL_SPREAD = 0.035f;
	private static final float STILL_MAX = 0.12f;
	/** Once a bias is known, a new still window may only move it this much (a slow, steady pan is not drift). */
	private static final float BIAS_STEP = 0.04f;
	private static final long STILL_NS = 800_000_000L;

	private static boolean haveGravity;
	private static float bx, by, bz; // gyro bias
	private static boolean haveBias;
	// stillness window
	private static long winStart;
	private static float wx, wy, wz, wMinX, wMaxX, wMinY, wMaxY, wMinZ, wMaxZ;
	private static int wn;
	// manual calibration
	private static long calibrateUntil;
	private static float cx, cy, cz;
	private static int cn;
	private static float smYaw, smPitch;

	/** Hold the phone still (or lay it down) for about 1.5 s after calling this. */
	public static void calibrateNow() {
		if (useRotation) return; // the fused sensor does not drift
		if (state == State.UNAVAILABLE || (state == State.UNTRIED && !Platform.isAndroid())) return;
		calibrateUntil = -1; // armed: starts at the next gyro event
		armedAt = System.nanoTime();
	}

	private static long armedAt;

	public static boolean isCalibrating() {
		// Give up if no gyro data arrives (sensor missing or not started).
		if (calibrateUntil == -1 && System.nanoTime() - armedAt > 3_000_000_000L && armedAt != 0) calibrateUntil = 0;
		return calibrateUntil != 0;
	}

	/** Visible for tests. Feeds one raw sensor event. */
	static void feed(int kind, float x, float y, float z, long ts) {
		if (kind == 4 || kind == 5) {
			feedRotation(x, y, z, kind == 5, ts);
			return;
		}
		if (kind == 2 || kind == 3) {
			if (kind == 3) haveGravity = true;
			else if (haveGravity) return;
			float len = (float) Math.sqrt(x * x + y * y + z * z);
			if (len < 1e-3f) return;
			x /= len; y /= len; z /= len;
			if (!haveUp) {
				ux = x; uy = y; uz = z;
				haveUp = true;
			} else {
				// The gravity sensor is already steady; raw acceleration is shaken by every jerk.
				float a = kind == 3 ? 0.3f : 0.02f;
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

		updateBias(x, y, z, ts);
		x -= bx; y -= by; z -= bz;
		if (calibrateUntil != 0) return; // no turning while calibrating

		float ul = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
		float nx = ux / ul, ny = uy / ul, nz = uz / ul;
		// Phone axes (same mapping as the rotation-vector path): positive yaw = turning left,
		// positive pitch tips the view upward. "Up" only tells which way the phone is held.
		float yawRate, pitchRate;
		if (Math.abs(nx) >= Math.abs(ny)) {
			float sgn = nx < 0 ? -1 : 1;
			yawRate = sgn * x;
			pitchRate = -sgn * y;
		} else {
			float sgn = ny < 0 ? -1 : 1;
			yawRate = sgn * y;
			pitchRate = sgn * x;
		}

		float m = (float) Math.sqrt(yawRate * yawRate + pitchRate * pitchRate);
		if (m > MAX_RATE) {
			yawRate *= MAX_RATE / m;
			pitchRate *= MAX_RATE / m;
			m = MAX_RATE;
		}
		float gain = m <= DEAD ? 0 : m >= FULL ? 1 : (m - DEAD) / (FULL - DEAD);
		yawRate *= gain;
		pitchRate *= gain;
		smYaw += (yawRate - smYaw) * 0.3f;
		smPitch += (pitchRate - smPitch) * 0.3f;
		if (m < SMOOTH_BELOW) {
			yawRate = smYaw;
			pitchRate = smPitch;
		}
		float deg = (float) Math.toDegrees(dt);
		pendingYaw += -yawRate * deg;   // Minecraft yaw grows when turning right
		pendingPitch += -pitchRate * deg; // Minecraft pitch grows when looking down
	}

	// ---- game rotation vector (preferred, like Amethyst's own gyro) ----
	private static boolean useRotation, haveQ;
	private static double qx, qy, qz, qw;
	private static float accYaw, accPitch, prevYaw, prevPitch;
	/** Movement is collected and handed on once it passes this (degrees), so tiny jitter never moves the view but slow aim is kept. */
	private static final float RELEASE_DEG = 0.04f;
	/** A single sensor step larger than this (degrees) is a glitch, not a hand movement. */
	private static final float MAX_STEP_DEG = 25f;

	/** True when Android's fused orientation sensor is used (no drift, nothing to calibrate). */
	public static boolean usesRotationSensor() {
		return useRotation;
	}

	/**
	 * Android's game rotation vector is the phone's orientation, already fused from gyroscope and
	 * accelerometer and corrected for drift. The change between two readings is the exact turn of
	 * the phone, so no bias, dead zone or "up" estimation is needed.
	 */
	private static void feedRotation(float x, float y, float z, boolean negativeW, long ts) {
		useRotation = true;
		// w's sign matters: (x, y, z, +w) and (x, y, z, -w) are different orientations. 0.3.2 assumed
		// +w, which mirrored the turn and made it crawl then jump whenever the real w went negative.
		double w = Math.sqrt(Math.max(0, 1 - x * x - y * y - z * z));
		if (negativeW) w = -w;
		if (!haveQ) {
			qx = x; qy = y; qz = z; qw = w;
			haveQ = true;
			return;
		}
		// delta in the phone's own frame: d = conj(prev) * cur
		double dw = qw * w + qx * x + qy * y + qz * z;
		double dx = qw * x - qx * w - qy * z + qz * y;
		double dy = qw * y + qx * z - qy * w - qz * x;
		double dz = qw * z - qx * y + qy * x - qz * w;
		// "up" (world +z) seen from the phone, from the previous orientation
		double ux0 = 2 * (qx * qz - qw * qy), uy0 = 2 * (qy * qz + qw * qx), uz0 = 1 - 2 * (qx * qx + qy * qy);
		qx = x; qy = y; qz = z; qw = w;
		if (dw < 0) { dw = -dw; dx = -dx; dy = -dy; dz = -dz; }
		double vl = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (vl < 1e-9) return;
		double angle = 2 * Math.atan2(vl, dw);
		if (Math.toDegrees(angle) > MAX_STEP_DEG) return;
		double rx = dx / vl * angle, ry = dy / vl * angle, rz = dz / vl * angle; // radians, phone frame
		if (calibrateUntil != 0) calibrateUntil = 0; // nothing to calibrate with this sensor
		ux = (float) ux0; uy = (float) uy0; uz = (float) uz0;
		haveUp = true;
		// Phone-axis mapping, like Amethyst and console gyro aiming: turning the phone about its own
		// up/down axis turns the view, tilting it about its own left/right axis looks up or down,
		// however far back the phone is tilted. "Up" only decides which way the phone is held.
		double yaw, pitch;
		if (Math.abs(ux0) >= Math.abs(uy0)) { // landscape
			double s = Math.signum(ux0) == 0 ? 1 : Math.signum(ux0);
			yaw = s * rx;
			pitch = -s * ry;
		} else { // portrait
			double s = Math.signum(uy0);
			yaw = s * ry;
			pitch = s * rx;
		}
		float yd = (float) Math.toDegrees(-yaw), pd = (float) Math.toDegrees(-pitch);
		// light smoothing: average with the previous step (Amethyst's "gyro smoothing")
		float sy = (yd + prevYaw) * 0.5f, sp = (pd + prevPitch) * 0.5f;
		prevYaw = yd;
		prevPitch = pd;
		accYaw += sy;
		accPitch += sp;
		if (Math.abs(accYaw) + Math.abs(accPitch) > RELEASE_DEG) {
			pendingYaw += accYaw;
			pendingPitch += accPitch;
			accYaw = accPitch = 0;
		}
	}

	/** Learns the gyro's zero point whenever the phone is held still, so it does not drift. */
	private static void updateBias(float x, float y, float z, long ts) {
		if (calibrateUntil == -1) {
			calibrateUntil = ts + 1_500_000_000L;
			cx = cy = cz = 0;
			cn = 0;
		}
		if (calibrateUntil > 0) {
			cx += x; cy += y; cz += z; cn++;
			if (ts >= calibrateUntil) {
				if (cn > 0) {
					bx = cx / cn; by = cy / cn; bz = cz / cn;
					haveBias = true;
				}
				calibrateUntil = 0;
				resetWindow(ts);
			}
			return;
		}
		float lim = haveBias ? BIAS_STEP : STILL_MAX;
		boolean inRange = Math.abs(x - bx) < lim && Math.abs(y - by) < lim && Math.abs(z - bz) < lim;
		if (wn == 0) resetWindow(ts);
		wMinX = Math.min(wMinX, x); wMaxX = Math.max(wMaxX, x);
		wMinY = Math.min(wMinY, y); wMaxY = Math.max(wMaxY, y);
		wMinZ = Math.min(wMinZ, z); wMaxZ = Math.max(wMaxZ, z);
		wx += x; wy += y; wz += z; wn++;
		boolean steady = inRange && wMaxX - wMinX < STILL_SPREAD && wMaxY - wMinY < STILL_SPREAD && wMaxZ - wMinZ < STILL_SPREAD;
		if (!steady) {
			resetWindow(ts);
			return;
		}
		if (ts - winStart >= STILL_NS) {
			float mx = wx / wn, my = wy / wn, mz = wz / wn;
			float a = haveBias ? 0.5f : 1f;
			bx += (mx - bx) * a; by += (my - by) * a; bz += (mz - bz) * a;
			haveBias = true;
			resetWindow(ts);
		}
	}

	private static void resetWindow(long ts) {
		winStart = ts;
		wx = wy = wz = 0;
		wn = 0;
		wMinX = wMinY = wMinZ = Float.MAX_VALUE;
		wMaxX = wMaxY = wMaxZ = -Float.MAX_VALUE;
	}

	/** Visible for tests. */
	static void resetForTest() {
		haveUp = false;
		haveGravity = false;
		haveBias = false;
		bx = by = bz = 0;
		smYaw = smPitch = 0;
		calibrateUntil = 0;
		armedAt = 0;
		useRotation = haveQ = false;
		accYaw = accPitch = prevYaw = prevPitch = 0;
		wn = 0;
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
