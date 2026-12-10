package dev.wynnmobile.mixin;

import dev.wynnmobile.gui.InventoryTouch;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The normal hover tooltip follows the cursor, which the launcher leaves wherever the last finger
 * lifted. With touch controls only the selected item shows its tooltip (drawn by InventoryTouch).
 */
//? if >=26.4 {
/*@Mixin(net.minecraft.client.gui.components.inventory.SlotWidget.class)
public abstract class ContainerTooltipMixin {
	@Inject(method = "extractTooltipForNextRenderPass", at = @At("HEAD"), cancellable = true)
	private void wynnmobile$touchTooltip(GuiGraphics g, CallbackInfo ci) {
		if (InventoryTouch.hideVanillaTooltip()) ci.cancel();
	}
}
*///?} else {
@Mixin(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class)
public abstract class ContainerTooltipMixin {
	//? if >=26.1 {
	/*@Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true)
	*///?} else {
	@Inject(method = "renderTooltip", at = @At("HEAD"), cancellable = true)
	//?}
	private void wynnmobile$touchTooltip(GuiGraphics g, int x, int y, CallbackInfo ci) {
		if (InventoryTouch.hideVanillaTooltip()) ci.cancel();
	}
}
//?}
