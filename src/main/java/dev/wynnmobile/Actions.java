package dev.wynnmobile;

import dev.wynnmobile.combat.ClassDetector;
import dev.wynnmobile.mixin.KeyMappingAccessor;
import dev.wynnmobile.mixin.MinecraftInvoker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;

/** Game actions triggered by touch controls. Each call is one player input, never a loop. */
public final class Actions {
	private Actions() {}

	private static Minecraft mc() { return Minecraft.getInstance(); }

	/** Queues one press of a key binding, exactly as if its key was tapped. */
	public static void tapKey(KeyMapping key) {
		KeyMappingAccessor acc = (KeyMappingAccessor) key;
		acc.wynnmobile$setClickCount(acc.wynnmobile$getClickCount() + 1);
	}

	/** Basic attack: left click for most classes, right click for archers (Wynncraft convention). */
	public static void basicAttack() {
		Minecraft mc = mc();
		if (mc.player == null || dev.wynnmobile.MC.screen() != null) return;
		// Archers attack with right click. Send the bare use-item packet (like Wynntils does) so the
		// client does not start a vanilla "drink potion" animation on Wynncraft's potion-based weapons.
		if (ClassDetector.isArcher()) {
			spellRightClick();
		} else {
			((MinecraftInvoker) mc).wynnmobile$startAttack();
		}
	}

	/** Vanilla left click (attack / arm swing), exactly as the mouse button does it. */
	public static void leftClick() {
		Minecraft mc = mc();
		if (mc.player == null || dev.wynnmobile.MC.screen() != null) return;
		((MinecraftInvoker) mc).wynnmobile$startAttack();
	}

	/** Vanilla right click on whatever the crosshair points at (NPCs, chests, items). */
	public static void useItem() {
		Minecraft mc = mc();
		if (mc.player == null || dev.wynnmobile.MC.screen() != null) return;
		((MinecraftInvoker) mc).wynnmobile$startUseItem();
	}

	/** A raw left click as Wynncraft's spell input sees it: an arm swing. */
	public static void spellLeftClick() {
		Minecraft mc = mc();
		if (mc.player == null) return;
		//? if >=26.3 {
		/*// 26.3 split the arm swing (animation only) from the packet that tells the server about it.
		mc.player.swing(InteractionHand.MAIN_HAND, mc.player.getMainHandItem().getAttackAnimation(), false);
		mc.player.connection.send(net.minecraft.network.protocol.game.ServerboundPunchPacket.INSTANCE);
		*///?} else {
		mc.player.swing(InteractionHand.MAIN_HAND);
		//?}
	}

	/** A raw right click as Wynncraft's spell input sees it: a use-item packet. */
	public static void spellRightClick() {
		Minecraft mc = mc();
		if (mc.player == null || mc.getConnection() == null) return;
		mc.getConnection().send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), mc.player.getXRot()));
	}

	/** Set while we deliberately send a scroll, so the in-game scroll blocker lets it through. */
	public static boolean allowScroll;

	/**
	 * One mouse-wheel notch, exactly like a real scroll (dy > 0 = up). Real scrolling is blocked
	 * in-game because the launcher fakes it from two-finger touches; these arrows replace it, e.g.
	 * for Wynncraft's class selection.
	 */
	public static void scroll(double dy) {
		Minecraft mc = mc();
		allowScroll = true;
		try {
			((dev.wynnmobile.mixin.MouseHandlerInvoker) mc.mouseHandler).wynnmobile$invokeScroll(mc.getWindow().handle(), 0, dy);
		} finally {
			allowScroll = false;
		}
	}

	public static void selectHotbar(int slot) {
		Minecraft mc = mc();
		if (mc.player == null || slot < 0 || slot >= 9) return;
		//? if >=1.21.5 {
		mc.player.getInventory().setSelectedSlot(slot);
		//?} else {
		/*mc.player.getInventory().selected = slot;
		*///?}
	}

	public static void haptic() {
		if (dev.wynnmobile.config.WMConfig.get().haptics && WynnMobile.proxy() != null) WynnMobile.proxy().vibrate();
	}
}
