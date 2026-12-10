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
	private static final float[] values = new float[MAX * 5];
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
				r = NativeGyro.start0(16000); // Amethyst's default: one update per 16 ms
			} catch (Throwable t) {
				r = -100;
			}
			if (r == 1) {
				state = State.RUNNING;
				lastGyroTs = 0;
				resetRotation(); // no jump from an old orientation
				minClockOffset = Long.MAX_VALUE;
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

	/** Vanilla mouse turn per pixel relative to its default (0.15 degrees at 100% sensitivity). */
	private static float mouseScale() {
		try {
			double sens = net.minecraft.client.Minecraft.getInstance().options.sensitivity().get();
			double f = sens * 0.6 + 0.2;
			return (float) (f * f * f * 8.0);
		} catch (Throwable t) {
			return 1f;
		}
	}

	/** Drains sensor events and returns {yawDegrees, pitchDegrees} to add to the camera. */
	public static float[] poll() {
		if (state != State.RUNNING) return null;
		int n = NativeGyro.read0(values, times, MAX);
		countRate(n);
		int stale = 0;
		long nowNs = System.nanoTime();
		for (int i = 0; i < n; i++) {
			int o = i * 5;
			// Skip a backlog (readings left over from while the game was not polling): playing it back
			// would turn the camera late and all at once. The sensor clock and System.nanoTime differ by a
			// fixed offset (Android stamps sensors with boot time), so age = offset - smallest offset seen.
			long off = nowNs - times[i];
			if (off < minClockOffset) minClockOffset = off;
			if (off - minClockOffset > STALE_NS) { stale++; continue; }
			if (recording) rec.append("e,").append(times[i]).append(',').append((int) values[o]).append(',')
				.append(values[o + 1]).append(',').append(values[o + 2]).append(',').append(values[o + 3]).append(',').append(values[o + 4]).append('\n');
			feed((int) values[o], values[o + 1], values[o + 2], values[o + 3], values[o + 4], times[i]);
		}
		WMConfig cfg = WMConfig.get();
		// Rotation path: pending is in Amethyst's units at vanilla's default mouse sensitivity. Amethyst's
		// gyro moves the mouse, so it also scales with the game's Mouse Sensitivity; do the same.
		float s = useRotation ? cfg.gyroScale * mouseScale() : cfg.gyroScale * AMETHYST_SPEED;
		float lim = useRotation ? 180 : 30;
		float yaw = Math.max(-lim, Math.min(lim, pendingYaw)), pitch = Math.max(-lim, Math.min(lim, pendingPitch));
		float[] out = {yaw * s * (cfg.gyroInvertX ? -1 : 1), pitch * s * (cfg.gyroInvertY ? -1 : 1)};
		pendingYaw = pendingPitch = 0;
		if (recording) {
			rec.append("p,").append(System.nanoTime()).append(',').append(n).append(',').append(out[0]).append(',').append(out[1])
				.append(',').append(s).append(',').append(stale).append('\n');
			if (System.currentTimeMillis() >= recordUntil) finishRecording();
		}
		return out;
	}

	// ---- "Record gyro test": raw events and per-frame output to a CSV, for debugging real phones ----
	private static boolean recording;
	private static long recordUntil;
	private static final StringBuilder rec = new StringBuilder();
	/** Where the last recording was saved, or null. */
	public static String lastRecording;

	public static void startRecording(int seconds) {
		rec.setLength(0);
		WMConfig c = WMConfig.get();
		rec.append("# WynnMobile gyro recording. e,timestampNs,kind,x,y,z,w  p,frameNs,events,yawOut,pitchOut,scale,skippedStale\n");
		rec.append("# gyroScale=").append(c.gyroScale).append(" invertX=").append(c.gyroInvertX).append(" invertY=").append(c.gyroInvertY)
			.append(" onlyWhileAiming=").append(c.gyroOnlyWhileAiming).append(" mouseScale=").append(mouseScale()).append(" version=2 (e lines end with w)\n");
		recordUntil = System.currentTimeMillis() + seconds * 1000L;
		recording = true;
	}

	public static boolean isRecording() {
		return recording;
	}

	public static int recordingSecondsLeft() {
		return (int) Math.max(0, (recordUntil - System.currentTimeMillis() + 999) / 1000);
	}

	private static void finishRecording() {
		recording = false;
		try {
			java.nio.file.Path dir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir();
			java.nio.file.Path f = dir.resolve("wynnmobile-gyro-" + System.currentTimeMillis() / 1000 + ".csv");
			java.nio.file.Files.writeString(f, rec);
			lastRecording = f.toString();
			dev.wynnmobile.WynnMobile.LOGGER.info("Gyro recording saved to {}", f);
		} catch (Exception e) {
			lastRecording = "failed: " + e;
		}
		rec.setLength(0);
		if (onRecordingSaved != null) onRecordingSaved.accept(lastRecording);
	}

	/** Set by the HUD to tell the player where the file went (keeps this class free of game classes). */
	public static java.util.function.Consumer<String> onRecordingSaved;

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

	private static final long STALE_NS = 200_000_000L;
	private static long minClockOffset = Long.MAX_VALUE;

	/** Visible for tests. Feeds one raw sensor event (w = NaN when unknown, e.g. old recordings). */
	static void feed(int kind, float x, float y, float z, long ts) {
		feed(kind, x, y, z, Float.NaN, ts);
	}

	/** Visible for tests. Feeds one raw sensor event; for the rotation vector w is the sensor's 4th value. */
	static void feed(int kind, float x, float y, float z, float w, long ts) {
		if (kind == 4 || kind == 5) {
			feedRotation(x, y, z, w, kind == 5, ts);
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

	// ---- update rate, shown in settings and logged once ----
	private static long rateWindowStart;
	private static int rateCount;
	private static float rateHz;
	private static boolean rateLogged;

	private static void countRate(int n) {
		long now = System.nanoTime();
		if (rateWindowStart == 0) rateWindowStart = now;
		rateCount += n;
		if (now - rateWindowStart >= 1_000_000_000L) {
			rateHz = rateCount * 1e9f / (now - rateWindowStart);
			rateCount = 0;
			rateWindowStart = now;
			if (!rateLogged && rateHz > 0) {
				rateLogged = true;
				dev.wynnmobile.WynnMobile.LOGGER.info("Gyro: {} at {} updates/s", useRotation ? "rotation vector" : "raw gyroscope", Math.round(rateHz));
			}
		}
	}

	/** Sensor updates per second over the last second while running, or 0. */
	public static float rateHz() {
		return state == State.RUNNING ? rateHz : 0;
	}

	/** True when Android's fused orientation sensor is used (no drift, nothing to calibrate). */
	public static boolean usesRotationSensor() {
		return useRotation;
	}

	// Previous and current rotation matrices (4x4, row-major), as Android's SensorManager builds them.
	private static final float[] prevR = new float[16], curR = new float[16];
	private static final float[] angleChange = new float[3];
	private static int warmup;
	// Amethyst's 2-sample moving average ("gyro smoothing", on by default there).
	private static final float[][] history = new float[2][3];
	private static int historyIndex = -1;
	private static float xTotal, yTotal;
	// Sub-threshold movement waiting to be applied, in Amethyst's mouse-pixel units.
	private static float storedX, storedY;
	private static final float SINGLE_AXIS_THRESHOLD = 1.13f, MULTI_AXIS_THRESHOLD = 1.3f;
	/** Amethyst turns 1 radian of phone rotation into 1000 mouse pixels; vanilla turns a pixel into 0.15 degrees. */
	private static final float PIXELS_PER_RADIAN = 1000f, DEGREES_PER_PIXEL = 0.15f;
	/** gyroSpeed that equals Amethyst's default: 1000 px/rad x 0.15 deg/px = 150 deg/rad. */
	public static final float AMETHYST_SPEED = (float) (PIXELS_PER_RADIAN * DEGREES_PER_PIXEL / Math.toDegrees(1));

	/**
	 * A line-by-line port of Amethyst's GyroControl.onSensorChanged (customcontrols/mouse/GyroControl.java):
	 * game rotation vector -> rotation matrix -> SensorManager.getAngleChange against the previous
	 * matrix -> 2-sample average -> collected until it passes 1.13 px on one axis (1.3 px both) ->
	 * applied with the landscape factors Amethyst uses. Results are degrees for the camera.
	 */
	private static void feedRotation(float x, float y, float z, float sensorW, boolean negativeW, long ts) {
		useRotation = true;
		if (calibrateUntil != 0) calibrateUntil = 0; // nothing to calibrate with this sensor
		// A gap in the sensor stream (skipped backlog, paused game): the previous reading is stale, so
		// start over instead of turning the camera by everything that happened during the gap.
		if (haveQ && lastRotTs != 0 && (ts - lastRotTs > 200_000_000L || ts < lastRotTs)) resetRotation();
		lastRotTs = ts;
		System.arraycopy(curR, 0, prevR, 0, 16);
		// Use the sensor's own w (event.values[3]), exactly as Amethyst passes all of event.values to
		// getRotationMatrixFromVector. Only rebuild it (|w| from the unit length) if the sensor gave none.
		float w = sensorW;
		if (Float.isNaN(w) || Math.abs(x * x + y * y + z * z + w * w - 1) > 0.1f) {
			double rw = Math.sqrt(Math.max(0, 1 - x * x - y * y - z * z));
			w = (float) (negativeW ? -rw : rw);
		}
		getRotationMatrixFromVector(curR, x, y, z, w);
		if (!haveQ) {
			haveQ = true;
			warmup = 2; // Amethyst: the first readings can be bogus
			return;
		}
		if (warmup > 0) {
			warmup--;
			return;
		}
		getAngleChange(angleChange, curR, prevR);
		damper(angleChange);
		float sens = 1f; // speed is applied in poll() as gyroSpeed / AMETHYST_SPEED
		storedX += xAvg * PIXELS_PER_RADIAN * sens;
		storedY += yAvg * PIXELS_PER_RADIAN * sens;
		// Landscape factors (Amethyst: ROTATION_90 / orientation 225..315 -> x -1, y 1; the other side -> x 1, y -1).
		// Which side is up comes from the matrix: world up in phone coordinates is its bottom row.
		float upX = curR[8], upY = curR[9];
		float xFactor, yFactor;
		boolean swap = Math.abs(upY) > Math.abs(upX); // portrait (Amethyst swaps X and Y there)
		if (!swap) {
			xFactor = upX >= 0 ? -1 : 1;
			yFactor = upX >= 0 ? 1 : -1;
		} else {
			xFactor = upY >= 0 ? 1 : -1;
			yFactor = upY >= 0 ? 1 : -1;
		}
		float ax = Math.abs(storedX), ay = Math.abs(storedY);
		float mouseDx = 0, mouseDy = 0;
		if (ax + ay > MULTI_AXIS_THRESHOLD) {
			mouseDx = -((swap ? storedY : storedX) * xFactor);
			mouseDy = (swap ? storedX : storedY) * yFactor;
			storedX = storedY = 0;
		} else {
			if (ax > SINGLE_AXIS_THRESHOLD) {
				mouseDx = -((swap ? storedY : storedX) * xFactor);
				storedX = 0;
			}
			if (ay > SINGLE_AXIS_THRESHOLD) {
				mouseDy = (swap ? storedX : storedY) * yFactor;
				storedY = 0;
			}
		}
		// Amethyst moves the mouse; Minecraft turns 0.15 degrees per pixel at default sensitivity.
		pendingYaw += mouseDx * DEGREES_PER_PIXEL;
		pendingPitch += mouseDy * DEGREES_PER_PIXEL;
	}

	private static float xAvg, yAvg;
	private static long lastRotTs;

	private static void damper(float[] a) {
		historyIndex++;
		if (historyIndex >= history.length) historyIndex = 0;
		xTotal -= history[historyIndex][1];
		yTotal -= history[historyIndex][2];
		System.arraycopy(a, 0, history[historyIndex], 0, 3);
		xTotal += history[historyIndex][1];
		yTotal += history[historyIndex][2];
		xAvg = xTotal / history.length;
		yAvg = yTotal / history.length;
	}

	private static void resetRotation() {
		haveQ = false;
		historyIndex = -1;
		xTotal = yTotal = xAvg = yAvg = 0;
		for (float[] h : history) java.util.Arrays.fill(h, 0);
		storedX = storedY = 0;
		lastRotTs = 0;
	}

	/** android.hardware.SensorManager.getRotationMatrixFromVector, 4x4 form. */
	static void getRotationMatrixFromVector(float[] R, float q1, float q2, float q3, float q0) {
		float sq_q1 = 2 * q1 * q1, sq_q2 = 2 * q2 * q2, sq_q3 = 2 * q3 * q3;
		float q1_q2 = 2 * q1 * q2, q3_q0 = 2 * q3 * q0, q1_q3 = 2 * q1 * q3;
		float q2_q0 = 2 * q2 * q0, q2_q3 = 2 * q2 * q3, q1_q0 = 2 * q1 * q0;
		R[0] = 1 - sq_q2 - sq_q3; R[1] = q1_q2 - q3_q0; R[2] = q1_q3 + q2_q0; R[3] = 0;
		R[4] = q1_q2 + q3_q0; R[5] = 1 - sq_q1 - sq_q3; R[6] = q2_q3 - q1_q0; R[7] = 0;
		R[8] = q1_q3 - q2_q0; R[9] = q2_q3 + q1_q0; R[10] = 1 - sq_q1 - sq_q2; R[11] = 0;
		R[12] = R[13] = R[14] = 0; R[15] = 1;
	}

	/** android.hardware.SensorManager.getAngleChange, 4x4 form. */
	static void getAngleChange(float[] angle, float[] R, float[] prevR) {
		float ri0 = R[0], ri1 = R[1], ri2 = R[2], ri3 = R[4], ri4 = R[5], ri5 = R[6], ri6 = R[8], ri7 = R[9], ri8 = R[10];
		float pri0 = prevR[0], pri1 = prevR[1], pri2 = prevR[2], pri3 = prevR[4], pri4 = prevR[5], pri5 = prevR[6],
			pri6 = prevR[8], pri7 = prevR[9], pri8 = prevR[10];
		float rd1 = pri0 * ri1 + pri3 * ri4 + pri6 * ri7;
		float rd4 = pri1 * ri1 + pri4 * ri4 + pri7 * ri7;
		float rd6 = pri2 * ri0 + pri5 * ri3 + pri8 * ri6;
		float rd7 = pri2 * ri1 + pri5 * ri4 + pri8 * ri7;
		float rd8 = pri2 * ri2 + pri5 * ri5 + pri8 * ri8;
		angle[0] = (float) Math.atan2(rd1, rd4);
		angle[1] = (float) Math.asin(Math.max(-1, Math.min(1, -rd7)));
		angle[2] = (float) Math.atan2(-rd6, rd8);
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
		useRotation = false;
		resetRotation();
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
