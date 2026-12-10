package dev.wynnmobile.mixin;

import dev.wynnmobile.gui.wynntils.WynntilsTouch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While a hold menu is open on a Wynntils screen, the hover tooltip of whatever is under the
 * finger would be drawn over the menu; it is hidden until the menu closes.
 */
//? if >=26.1 {
/*@Mixin(net.minecraft.client.gui.GuiGraphicsExtractor.class)
*///?} else {
@Mixin(net.minecraft.client.gui.GuiGraphics.class)
//?}
public abstract class TooltipSuppressMixin {
	//? if >=1.21.6 {
	@Inject(method = "setTooltipForNextFrameInternal", at = @At("HEAD"), cancellable = true)
	//?} else {
	/*@Inject(method = "renderTooltipInternal", at = @At("HEAD"), cancellable = true)
	*///?}
	private void wynnmobile$hideUnderMenu(CallbackInfo ci) {
		if (WynntilsTouch.hidesTooltips()) ci.cancel();
	}
}
