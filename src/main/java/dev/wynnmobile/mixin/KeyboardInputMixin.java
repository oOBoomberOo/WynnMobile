package dev.wynnmobile.mixin;

import dev.wynnmobile.WynnMobile;
import dev.wynnmobile.camera.ActionCamera;
import dev.wynnmobile.control.TouchHud;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds the virtual joystick and the jump/sneak/sprint buttons into player movement. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
	@Inject(method = "tick", at = @At("TAIL"))
	private void wynnmobile$touchMovement(CallbackInfo ci) {
		if (!WynnMobile.isActive()) return;
		float jx = TouchHud.moveX, jy = TouchHud.moveY;
		boolean action = ActionCamera.isActive();
		//? if >=1.21.5 {
		Vec2 move = this.moveVector;
		//?} else {
		/*Vec2 move = new Vec2(this.leftImpulse, this.forwardImpulse);
		*///?}
		if (jx != 0 || jy != 0) {
			move = action ? ActionCamera.movement(jx, jy) : new Vec2(-jx, jy);
		} else if (action) {
			ActionCamera.movement(0, 0);
		}
		//? if >=1.21.5 {
		this.moveVector = move;
		//?} else {
		/*this.leftImpulse = move.x;
		this.forwardImpulse = move.y;
		*///?}
		Input k = this.keyPresses;
		boolean sprint = k.sprint() || (TouchHud.sprint && (!action || ActionCamera.sprintAllowed()));
		this.keyPresses = new Input(
			k.forward() || move.y > 0.3f,
			k.backward() || move.y < -0.3f,
			k.left() || move.x > 0.3f,
			k.right() || move.x < -0.3f,
			k.jump() || TouchHud.jumpHeld,
			k.shift() || TouchHud.sneakToggled || TouchHud.sneakPulseTicks > 0,
			sprint
		);
	}
}
