package dev.wynnmobile.camera;

import dev.wynnmobile.WynnMobile;
import dev.wynnmobile.config.WMConfig;
import dev.wynnmobile.control.TouchHud;
import dev.wynnmobile.target.Projection;
import java.util.ArrayDeque;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * Fixed-angle "Action camera" (Dungeons style). The camera hovers behind and above the player at
 * about vanilla third-person distance and is stopped by walls exactly like vanilla F5, so it never
 * shows anything the player could not see. The player faces where they run, where they drag the
 * attack button, or where they tap. It steps aside automatically when the server takes the camera
 * (cutscenes, spectating, riding a non-mount entity) and comes back afterwards.
 */
public final class ActionCamera {
	public static float camYaw, camPitch = 42;
	private static boolean aiming, initialised, weChangedPerspective;
	private static float aimYaw;
	private static long faceUntil;
	private static float facePitch;
	private static CameraType savedType = CameraType.FIRST_PERSON;
	private static final ArrayDeque<Long> forcedRotations = new ArrayDeque<>();
	private static long cutsceneUntil;

	private ActionCamera() {}

	public static boolean isEnabled() {
		return WynnMobile.isActive() && WMConfig.get().cameraMode == WMConfig.CameraMode.ACTION;
	}

	/** Enabled and not currently yielding to the server. */
	public static boolean isActive() {
		return isEnabled() && !shouldYield();
	}

	public static void toggle() {
		WMConfig cfg = WMConfig.get();
		cfg.cameraMode = cfg.cameraMode == WMConfig.CameraMode.ACTION ? WMConfig.CameraMode.FREE : WMConfig.CameraMode.ACTION;
		WMConfig.save();
		initialised = false;
	}

	/** True while the game, not the player, should control the camera. */
	public static boolean shouldYield() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null) return true;
		if (mc.getCameraEntity() != p) return true; // spectating / server camera entity
		if (p.isSpectator() || p.isSleeping()) return true;
		if (p.isPassenger() && !isMount(p.getVehicle())) return true; // cutscene seat
		return System.currentTimeMillis() < cutsceneUntil; // server is steering our rotation
	}

	public static boolean isRidingMount() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p != null && p.isPassenger() && isMount(p.getVehicle());
	}

	private static boolean isMount(Entity v) {
		if (v == null || v.isInvisible() || v instanceof ArmorStand) return false;
		return v instanceof AbstractHorse || v instanceof LivingEntity;
	}

	/** Called when the server forces our rotation (teleports, cutscene camera pans). */
	public static void onServerRotation() {
		long now = System.currentTimeMillis();
		forcedRotations.addLast(now);
		while (!forcedRotations.isEmpty() && now - forcedRotations.peekFirst() > 1000) forcedRotations.removeFirst();
		// One teleport is normal; a stream of forced rotations means a scripted camera.
		if (forcedRotations.size() >= 3) cutsceneUntil = now + 1500;
	}

	/** Client tick: manage perspective switching. */
	public static void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		boolean active = isActive();
		if (active) {
			if (!initialised) {
				camYaw = mc.player.getYRot();
				camPitch = WMConfig.get().actionPitch;
				initialised = true;
			}
			if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
				if (!weChangedPerspective) savedType = mc.options.getCameraType();
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				weChangedPerspective = true;
			}
		} else {
			if (weChangedPerspective) {
				mc.options.setCameraType(savedType);
				weChangedPerspective = false;
			}
			aiming = false;
			if (!isEnabled()) initialised = false;
		}
	}

	/** Vanilla third-person camera distance. */
	public static final float MAX_DISTANCE = 4f;

	public static float distance() {
		// Never further than vanilla F5 (4 blocks), mounted or not, so it shows nothing F5 could not.
		return Math.clamp(WMConfig.get().actionDistance, 2f, MAX_DISTANCE);
	}

	public static void orbit(float dx, float dy) {
		float s = WMConfig.get().lookSensitivity;
		camYaw += dx * s;
		camPitch = Math.clamp(camPitch + dy * s * 0.5f, 15f, 75f);
	}

	public static void aimFromDrag(float dx, float dy) {
		if (dx * dx + dy * dy < 100) return;
		aiming = true;
		aimYaw = camYaw + (float) Math.toDegrees(Math.atan2(dx, -dy));
	}

	public static void stopAim() {
		aiming = false;
	}

	/**
	 * Turn the player once toward the exact point under the finger. There is no snapping: if the
	 * ray under the finger misses a mob by a pixel, the player faces the ground behind it. Nothing
	 * here follows a target afterwards.
	 */
	public static void faceScreenPoint(float sx, float sy) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null) return;
		Vec3 origin = Projection.cameraPos();
		Vec3 end = origin.add(Projection.ray(sx, sy).scale(48));
		HitResult hit = mc.level.clip(new ClipContext(origin, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
		Vec3 target = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
		// An entity in front of that block, hit exactly by the same ray (its own box, not enlarged).
		var entityHit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
			p, origin, target, new net.minecraft.world.phys.AABB(origin, target).inflate(1), e -> e != p && e.isPickable(),
			origin.distanceToSqr(target));
		if (entityHit != null) target = entityHit.getLocation();
		Vec3 d = target.subtract(p.getEyePosition());
		float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
		float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
		// Turn smoothly toward it over a few frames (see frame()), not in one jump.
		turnYaw = yaw;
		turnPitch = Math.clamp(pitch, -90f, 90f);
		turning = true;
		lastFrameNs = 0;
		// Each tap turns at a slightly different speed (player's choice). The end point is always
		// exactly the tapped spot; only how fast it gets there varies.
		turnSpeed = 0.8f + RANDOM.nextFloat() * 0.45f;
		facePitch = turnPitch;
		faceUntil = System.currentTimeMillis() + FACE_HOLD_MS + 400;
	}

	/**
	 * Gyro in Action camera: turning the phone turns the character (left/right and up/down) while the
	 * camera keeps its fixed angle. It cancels a tap turn in progress (you are aiming by hand now) and,
	 * like a tap, the character keeps that facing for a moment while you run.
	 */
	public static void gyroTurn(float yawDeg, float pitchDeg) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null || !isActive()) return;
		turning = false;
		if (aiming) aimYaw += yawDeg; // dragging the attack pad: gyro fine-tunes that direction
		// Entity.turn scales by 0.15 and keeps the previous-frame rotation in step (smooth rendering).
		p.turn(yawDeg / 0.15, pitchDeg / 0.15);
		p.setYHeadRot(p.getYRot());
		facePitch = p.getXRot();
		// Only a deliberate turn holds the facing while running; hand tremor would otherwise keep the
		// character from ever facing where it runs.
		if (Math.abs(yawDeg) + Math.abs(pitchDeg) > GYRO_HOLD_DEG) faceUntil = System.currentTimeMillis() + FACE_HOLD_MS;
	}

	/** Per-frame gyro turn (degrees) that counts as aiming on purpose, about 30 degrees per second. */
	private static final float GYRO_HOLD_DEG = 0.5f;

	private static boolean turning;
	private static float turnYaw, turnPitch;
	private static long lastFrameNs;
	private static float turnSpeed = 1f;
	private static final java.util.Random RANDOM = new java.util.Random();
	/** Ease-out speed of the tap turn: about 90% of the way in 0.16 s. */
	private static final float TURN_RATE = 14f;
	/** ...but never slower than this, so the last few degrees do not crawl (degrees per second). */
	private static final float TURN_MIN_SPEED = 120f;

	/** Called every frame: advances a tap turn. Stops at once if you start aiming or the camera yields. */
	public static void frame() {
		if (!turning) return;
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null || !isActive() || aiming) {
			turning = false;
			return;
		}
		long now = System.nanoTime();
		float dt = lastFrameNs == 0 ? 1 / 60f : Math.min(0.1f, (now - lastFrameNs) / 1e9f);
		lastFrameNs = now;
		float dy = Mth.wrapDegrees(turnYaw - p.getYRot()), dp = turnPitch - p.getXRot();
		float wobble = turnSpeed * (0.9f + RANDOM.nextFloat() * 0.2f); // small frame-to-frame variation too
		float k = 1 - (float) Math.exp(-TURN_RATE * wobble * dt);
		float minStep = TURN_MIN_SPEED * wobble * dt;
		float sy = step(dy, k, minStep), sp = step(dp, k, minStep);
		p.setYRot(p.getYRot() + sy);
		p.setYHeadRot(p.getYRot());
		p.setXRot(p.getXRot() + sp);
		if (Math.abs(dy - sy) < 0.05f && Math.abs(dp - sp) < 0.05f) turning = false;
	}

	private static float step(float remaining, float k, float minStep) {
		float s = remaining * k;
		if (Math.abs(s) < minStep) s = Math.copySign(Math.min(minStep, Math.abs(remaining)), remaining);
		return s;
	}

	/** How long a tap keeps the character facing the tapped direction before running turns it again. */
	private static final long FACE_HOLD_MS = 700;

	/**
	 * Converts the joystick into movement for the fixed camera and turns the player to face the
	 * direction of travel (or the aim direction). Returns the vanilla move vector (x = left, y = forward).
	 */
	public static Vec2 movement(float jx, float jy) {
		LocalPlayer p = Minecraft.getInstance().player;
		float mag = Math.min(1f, (float) Math.sqrt(jx * jx + jy * jy));
		long now = System.currentTimeMillis();
		boolean recentlyFaced = now < faceUntil;
		float pitch = recentlyFaced ? facePitch : WMConfig.get().actionAimPitch;
		if (aiming) {
			setFacing(p, aimYaw, recentlyFaced ? facePitch : WMConfig.get().actionAimPitch);
		} else if (mag > 0 && !turning) {
			float moveYaw = camYaw + (float) Math.toDegrees(Math.atan2(jx, jy));
			if (!recentlyFaced) setFacing(p, moveYaw, pitch);
		}
		if (mag == 0) return Vec2.ZERO;
		float moveYaw = camYaw + (float) Math.toDegrees(Math.atan2(jx, jy));
		float delta = (float) Math.toRadians(Mth.wrapDegrees(moveYaw - p.getYRot()));
		return new Vec2((float) -Math.sin(delta) * mag, (float) Math.cos(delta) * mag);
	}

	private static void setFacing(LocalPlayer p, float yaw, float pitch) {
		// Turn quickly but not instantly so it reads as a character turning, not a snap.
		float current = p.getYRot();
		float next = current + Math.clamp(Mth.wrapDegrees(yaw - current), -60f, 60f);
		p.setYRot(next);
		p.setYHeadRot(next);
		p.setXRot(pitch);
	}

	public static boolean sprintAllowed() {
		return !aiming || Math.abs(TouchHud.moveX) < 0.4f;
	}
}
