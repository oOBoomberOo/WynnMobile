package dev.wynnmobile.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MouseHandler.class)
public interface MouseHandlerInvoker {
	@Invoker("onScroll")
	void wynnmobile$invokeScroll(long window, double dx, double dy);
}
