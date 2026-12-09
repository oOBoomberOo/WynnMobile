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
		if (mc.player == null || mc.screen != null) return;
		if (ClassDetector.isArcher()) useItem(); else ((MinecraftInvoker) mc).wynnmobile$startAttack();
	}

	/** Vanilla right click on whatever the crosshair points at (NPCs, chests, items). */
	public static void useItem() {
		Minecraft mc = mc();
		if (mc.player == null || mc.screen != null) return;
		((MinecraftInvoker) mc).wynnmobile$startUseItem();
	}

	/** A raw left click as Wynncraft's spell input sees it: an arm swing. */
	public static void spellLeftClick() {
		Minecraft mc = mc();
		if (mc.player != null) mc.player.swing(InteractionHand.MAIN_HAND);
	}

	/** A raw right click as Wynncraft's spell input sees it: a use-item packet. */
	public static void spellRightClick() {
		Minecraft mc = mc();
		if (mc.player == null || mc.getConnection() == null) return;
		mc.getConnection().send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), mc.player.getXRot()));
	}

	public static void selectHotbar(int slot) {
		Minecraft mc = mc();
		if (mc.player != null && slot >= 0 && slot < 9) mc.player.getInventory().setSelectedSlot(slot);
	}

	public static void haptic() {
		if (dev.wynnmobile.config.WMConfig.get().haptics && WynnMobile.proxy() != null) WynnMobile.proxy().vibrate();
	}
}
