package dev.wynnmobile.mixin;

import dev.wynnmobile.camera.ActionCamera;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Places the Action camera. Wall collision is vanilla's own third-person check. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow private float eyeHeight;
	@Shadow private float eyeHeightOld;

	@Shadow protected abstract void setRotation(float yaw, float pitch);
	@Shadow protected abstract void setPosition(double x, double y, double z);
	@Shadow protected abstract void move(float forward, float up, float right);
	@Shadow protected abstract float getMaxZoom(float distance);

	//? if >=26.1 {
	/*@Shadow private boolean detached;
	@Shadow private Entity entity;

	// 26.1+: the camera follows its entity in alignWithEntity (third-person distance included).
	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void wynnmobile$actionCamera(float partial, CallbackInfo ci) {
		boolean mirrored = net.minecraft.client.Minecraft.getInstance().options.getCameraType().isMirrored();
		wynnmobile$place(this.entity, this.detached, mirrored, partial);
	}
	*///?} else {
	@Inject(method = "setup", at = @At("TAIL"))
	private void wynnmobile$actionCamera(Level level, Entity entity, boolean detached, boolean mirrored, float partial, CallbackInfo ci) {
		wynnmobile$place(entity, detached, mirrored, partial);
	}
	//?}

	private void wynnmobile$place(Entity entity, boolean detached, boolean mirrored, float partial) {
		if (entity == null || !detached || mirrored || !ActionCamera.isActive()) return;
		this.setRotation(ActionCamera.camYaw, ActionCamera.camPitch);
		this.setPosition(
			Mth.lerp(partial, entity.xo, entity.getX()),
			Mth.lerp(partial, entity.yo, entity.getY()) + Mth.lerp(partial, this.eyeHeightOld, this.eyeHeight),
			Mth.lerp(partial, entity.zo, entity.getZ()));
		this.move(-this.getMaxZoom(ActionCamera.distance()), 0f, 0f);
	}
}
