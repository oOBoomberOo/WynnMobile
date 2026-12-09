package dev.wynnmobile.target;

import dev.wynnmobile.camera.ActionCamera;
import dev.wynnmobile.config.WMConfig;
import dev.wynnmobile.control.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Visual-only target marker. It never moves the camera or the player's aim: it highlights the
 * visible enemy nearest your crosshair, or one you tapped, and points to it when it leaves the screen.
 * Entities you cannot see (no line of sight) are never shown.
 */
public final class Targeting {
	/** The target marker stays off: no targeting of any kind (user decision, fair play). */
	private static final boolean MARKER_ENABLED = false;

	private static final double AUTO_RANGE = 20, TAP_RANGE = 32;
	private static LivingEntity tapped, auto;

	private Targeting() {}

	public static LivingEntity current() { return tapped != null ? tapped : auto; }

	public static void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || !MARKER_ENABLED) {
			tapped = auto = null;
			return;
		}
		if (tapped != null && !valid(player, tapped, TAP_RANGE)) tapped = null;
		auto = null;
		double best = Math.toRadians(35);
		Vec3 look = player.getViewVector(1f);
		for (Entity e : mc.level.getEntities(player, player.getBoundingBox().inflate(AUTO_RANGE))) {
			if (!(e instanceof LivingEntity le) || !valid(player, le, AUTO_RANGE)) continue;
			Vec3 to = le.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize();
			double angle = Math.acos(Math.max(-1, Math.min(1, to.dot(look))));
			if (angle < best) {
				best = angle;
				auto = le;
			}
		}
	}

	private static boolean valid(LocalPlayer player, LivingEntity e, double range) {
		return e.isAlive() && !e.isInvisible() && !(e instanceof ArmorStand) && !(e instanceof Player)
			&& e.distanceToSqr(player) <= range * range && player.hasLineOfSight(e);
	}

	/** A short tap on the open part of the screen. */
	public static void tap(float sx, float sy) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Projection.update();
		if (ActionCamera.isActive()) ActionCamera.faceScreenPoint(sx, sy);
		if (!MARKER_ENABLED) return;
		tapped = pick(sx, sy);
	}

	/** The visible entity whose on-screen box is closest to the tap. */
	private static LivingEntity pick(float sx, float sy) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		Vec3 origin = Projection.cameraPos();
		Vec3 dir = Projection.ray(sx, sy);
		LivingEntity best = null;
		double bestScore = Double.MAX_VALUE;
		for (Entity e : mc.level.getEntities(player, player.getBoundingBox().inflate(TAP_RANGE))) {
			if (!(e instanceof LivingEntity le) || !valid(player, le, TAP_RANGE)) continue;
			AABB box = le.getBoundingBox().inflate(0.6);
			var clip = box.clip(origin, origin.add(dir.scale(TAP_RANGE + 10)));
			float[] s = Projection.project(box.getCenter());
			if (clip.isEmpty() && (s == null || Math.hypot(s[0] - sx, s[1] - sy) > 28)) continue;
			double score = clip.isPresent() ? clip.get().distanceTo(origin) : 1000 + Math.hypot(s[0] - sx, s[1] - sy);
			if (score < bestScore) {
				bestScore = score;
				best = le;
			}
		}
		return best;
	}

	public static void render(GuiGraphics g) {
		LivingEntity t = current();
		if (t == null) return;
		Minecraft mc = Minecraft.getInstance();
		Projection.update();
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Vec3 centre = t.getPosition(partial).add(0, t.getBbHeight() * 0.55, 0);
		float[] s = Projection.project(centre);
		int color = tapped != null ? 0xFFFF5252 : 0xFFFFB74D;
		float w = g.guiWidth(), h = g.guiHeight();
		if (s != null && s[0] >= 0 && s[0] <= w && s[1] >= 0 && s[1] <= h) {
			float r = Math.max(7, Math.min(40, (float) (t.getBbHeight() * 0.75 / (s[2] * 0.1) )));
			Draw.ring(g, s[0], s[1], r, color);
			String name = t.hasCustomName() ? t.getCustomName().getString() : t.getName().getString();
			String info = Math.round(mc.player.distanceTo(t)) + "m";
			Draw.smallLabel(g, name.length() > 28 ? name.substring(0, 28) : name, s[0], s[1] - r - 9, color);
			Draw.smallLabel(g, info, s[0], s[1] + r + 5, color);
		} else if (tapped != null) {
			float angle = Projection.screenAngle(centre);
			float ex = w / 2 + (float) Math.sin(angle) * (w / 2 - 22);
			float ey = h / 2 - (float) Math.cos(angle) * (h / 2 - 22);
			Draw.arrow(g, ex, ey, 9, angle, color);
		}
	}

	public static void clear() {
		tapped = auto = null;
	}
}
