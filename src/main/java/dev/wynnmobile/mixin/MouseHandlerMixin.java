package dev.wynnmobile.mixin;

import com.mojang.blaze3d.platform.Window;
import dev.wynnmobile.WynnMobile;
import dev.wynnmobile.control.TouchHud;
import dev.wynnmobile.gui.GuiHelpers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In-game, the launcher's emulated mouse would turn the camera and click on its own. While touch
 * controls are on we keep the cursor free, swallow those emulated in-game clicks, and (when real
 * multi-touch is unavailable) turn the single emulated pointer into a touch for our controls.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@Shadow @Final private Minecraft minecraft;
	@Shadow private double xpos;
	@Shadow private double ypos;

	private boolean wynnmobile$mouseDown;

	private boolean wynnmobile$inGame() {
		return WynnMobile.isActive() && minecraft.screen == null && minecraft.getOverlay() == null && minecraft.player != null;
	}

	@ModifyVariable(method = "onButton", at = @At("HEAD"), argsOnly = true)
	private MouseButtonInfo wynnmobile$stickyShift(MouseButtonInfo info) {
		if (WynnMobile.isActive() && GuiHelpers.shiftLock && minecraft.screen instanceof AbstractContainerScreen<?>) {
			return new MouseButtonInfo(info.button(), info.modifiers() | 1);
		}
		return info;
	}

	@Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
	private void wynnmobile$onButton(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
		if (window != minecraft.getWindow().handle() || !wynnmobile$inGame()) {
			wynnmobile$mouseDown = false;
			// Swallow the launcher's copy of the touch that just opened a menu from a HUD button.
			if (minecraft.screen != null && WynnMobile.isActive() && System.currentTimeMillis() - TouchHud.screenOpenedAt < 400) ci.cancel();
			return;
		}
		if (TouchHud.usesMouseFallback() && info.button() == 0) {
			Window w = minecraft.getWindow();
			float x = (float) (xpos * w.getGuiScaledWidth() / w.getScreenWidth());
			float y = (float) (ypos * w.getGuiScaledHeight() / w.getScreenHeight());
			if (action == 1) {
				wynnmobile$mouseDown = true;
				TouchHud.pointer(TouchHud.MOUSE_ID, x, y);
			} else {
				wynnmobile$mouseDown = false;
				TouchHud.up(TouchHud.MOUSE_ID);
			}
		}
		ci.cancel();
	}

	@Inject(method = "onMove", at = @At("TAIL"))
	private void wynnmobile$onMove(long window, double x, double y, CallbackInfo ci) {
		if (wynnmobile$mouseDown && wynnmobile$inGame() && TouchHud.usesMouseFallback()) {
			Window w = minecraft.getWindow();
			TouchHud.pointer(TouchHud.MOUSE_ID, (float) (xpos * w.getGuiScaledWidth() / w.getScreenWidth()),
				(float) (ypos * w.getGuiScaledHeight() / w.getScreenHeight()));
		}
	}

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void wynnmobile$onScroll(long window, double dx, double dy, CallbackInfo ci) {
		// The launcher turns two fingers into scrolling, which would change the hotbar slot.
		// With touch controls on, slots only change by tapping the hotbar, so drop all in-game scrolls.
		if (wynnmobile$inGame() && !dev.wynnmobile.Actions.allowScroll) ci.cancel();
	}

	@Inject(method = "grabMouse", at = @At("HEAD"), cancellable = true)
	private void wynnmobile$grabMouse(CallbackInfo ci) {
		if (WynnMobile.isActive()) ci.cancel();
	}

	@Inject(method = "handleAccumulatedMovement", at = @At("TAIL"))
	private void wynnmobile$frame(CallbackInfo ci) {
		TouchHud.frame();
	}
}
