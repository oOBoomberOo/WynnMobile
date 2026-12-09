package dev.wynnmobile.target;

import dev.wynnmobile.WynnMobile;
import dev.wynnmobile.config.WMConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Outlines the mob that is exactly where you are aiming: the first living entity along your
 * look direction, stopped by blocks just like the vanilla crosshair. It is feedback only. It
 * never moves your aim and never shows anything behind a wall.
 */
public final class AimOutline {
	public static final int COLOR = 0xFF4A4A;
	private static Entity target;

	private AimOutline() {}

	public static boolean isTarget(Entity e) {
		return e != null && e == target;
	}

	public static void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		WMConfig cfg = WMConfig.get();
		if (p == null || mc.level == null || !WynnMobile.isActive() || !cfg.aimOutline) {
			target = null;
			return;
		}
		double range = Math.max(4, Math.min(64, cfg.aimOutlineRange));
		Vec3 eye = p.getEyePosition();
		Vec3 end = eye.add(p.getViewVector(1f).scale(range));
		HitResult block = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
		AABB area = p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0);
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, eye, end, area, AimOutline::aimable, eye.distanceToSqr(end));
		target = hit != null ? hit.getEntity() : null;
	}

	private static boolean aimable(Entity e) {
		return e instanceof LivingEntity le && le.isAlive() && !le.isInvisible() && !(le instanceof ArmorStand)
			&& !(le instanceof Player) && le.isPickable();
	}
}
