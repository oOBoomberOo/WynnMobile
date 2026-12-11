package dev.wynnmobile.mixin;

import net.minecraft.client.gui.components.AbstractScrollArea;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractScrollArea.class)
public interface AbstractScrollAreaInvoker {
	@Invoker("isOverScrollbar")
	boolean wynnmobile$isOverScrollbar(double x, double y);
}
