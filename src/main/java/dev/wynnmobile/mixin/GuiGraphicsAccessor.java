package dev.wynnmobile.mixin;

import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;

/** Before 1.21.6 the tooltip drawing method that takes a positioner is private. */
//? if >=26.1 {
/*@Mixin(net.minecraft.client.gui.GuiGraphicsExtractor.class)
*///?} else {
@Mixin(GuiGraphics.class)
//?}
public interface GuiGraphicsAccessor {
	//? if <1.21.6 {
	/*@org.spongepowered.asm.mixin.gen.Invoker("renderTooltipInternal")
	void wynnmobile$renderTooltip(net.minecraft.client.gui.Font font, java.util.List<net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent> lines,
		int x, int y, net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner positioner, net.minecraft.resources.Identifier style);
	*///?}
}
