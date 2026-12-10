package dev.wynnmobile.mixin;

import dev.wynnmobile.gui.wynntils.TooltipCapture;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remembers the tooltip lines a screen shows, so a hold can offer the actions they describe. */
@Mixin(ClientTextTooltip.class)
public abstract class ClientTextTooltipMixin {
	@Inject(method = "<init>", at = @At("RETURN"))
	private void wynnmobile$capture(FormattedCharSequence text, CallbackInfo ci) {
		TooltipCapture.line(text);
	}
}
