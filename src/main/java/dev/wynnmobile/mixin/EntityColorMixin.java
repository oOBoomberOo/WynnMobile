package dev.wynnmobile.mixin;

import dev.wynnmobile.target.AimOutline;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Colours the aim outline red. */
@Mixin(Entity.class)
public abstract class EntityColorMixin {
	@Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
	private void wynnmobile$aimColor(CallbackInfoReturnable<Integer> cir) {
		if (AimOutline.isTarget((Entity) (Object) this)) cir.setReturnValue(AimOutline.COLOR);
	}
}
