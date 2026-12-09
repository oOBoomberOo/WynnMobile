package dev.wynnmobile.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Minecraft.class)
public interface MinecraftInvoker {
	@Invoker("startAttack")
	boolean wynnmobile$startAttack();

	@Invoker("startUseItem")
	void wynnmobile$startUseItem();
}
