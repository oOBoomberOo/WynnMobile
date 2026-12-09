package dev.wynnmobile.mixin;

import dev.wynnmobile.target.AimOutline;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Draws the outline on the mob in your aim. */
@Mixin(Minecraft.class)
public abstract class GlowMixin {
	@Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
	private void wynnmobile$aimGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (AimOutline.isTarget(entity)) cir.setReturnValue(true);
	}
}
