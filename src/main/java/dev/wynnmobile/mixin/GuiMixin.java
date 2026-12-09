package dev.wynnmobile.mixin;

import dev.wynnmobile.wynn.Dialogue;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Watches the action bar so the Next button only shows during NPC dialogue. */
@Mixin(Gui.class)
public abstract class GuiMixin {
	@Inject(method = "setOverlayMessage", at = @At("HEAD"))
	private void wynnmobile$actionBar(Component message, boolean animate, CallbackInfo ci) {
		Dialogue.onActionBar(message);
	}
}
