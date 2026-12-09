package dev.wynnmobile.mixin;

import dev.wynnmobile.camera.ActionCamera;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Notices when the server steers our view (cutscenes) so the Action camera can step aside. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	@Inject(method = "handleMovePlayer", at = @At("TAIL"))
	private void wynnmobile$forcedMove(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
		ActionCamera.onServerRotation();
	}

	@Inject(method = "handleRotatePlayer", at = @At("TAIL"))
	private void wynnmobile$forcedRotate(ClientboundPlayerRotationPacket packet, CallbackInfo ci) {
		ActionCamera.onServerRotation();
	}
}
