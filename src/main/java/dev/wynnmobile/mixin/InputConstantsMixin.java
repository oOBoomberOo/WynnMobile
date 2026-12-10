package dev.wynnmobile.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.InputConstants;
import dev.wynnmobile.gui.wynntils.VirtualKeys;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Modifier keys held by a touch gesture (VirtualKeys) read as pressed. */
@Mixin(InputConstants.class)
public abstract class InputConstantsMixin {
	@ModifyReturnValue(method = "isKeyDown", at = @At("RETURN"))
	private static boolean wynnmobile$virtualKeys(boolean down, @Local(argsOnly = true, ordinal = 0) int key) {
		return down || VirtualKeys.isDown(key);
	}
}
