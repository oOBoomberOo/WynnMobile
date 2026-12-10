package dev.wynnmobile.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
public interface GameRendererInvoker {
	//? if <26.1 {
	@Invoker("getFov")
	float wynnmobile$getFov(Camera camera, float partialTick, boolean useFovSetting);
	//?}
	// 26.1+: the camera knows its own field of view (Camera.getFov), so nothing is needed here.
}
