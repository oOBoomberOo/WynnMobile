package dev.wynnmobile.combat;

import dev.wynnmobile.config.WMConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/** Works out whether the held weapon is an archer weapon (inverted click layout). */
public final class ClassDetector {
	private static ItemStack lastStack = ItemStack.EMPTY;
	private static boolean lastResult;

	private ClassDetector() {}

	public static boolean isArcher() {
		WMConfig.ClassMode mode = WMConfig.get().classMode;
		if (mode == WMConfig.ClassMode.ARCHER) return true;
		if (mode == WMConfig.ClassMode.OTHER) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return false;
		ItemStack stack = mc.player.getMainHandItem();
		if (stack == lastStack && (mc.player.tickCount & 15) != 0) return lastResult;
		lastStack = stack;
		lastResult = detect(stack);
		return lastResult;
	}

	private static boolean detect(ItemStack stack) {
		if (stack.isEmpty()) return false;
		if (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) return true;
		java.util.List<String> lines = new java.util.ArrayList<>();
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore != null) for (Component line : lore.lines()) lines.add(line.getString());
		var model = stack.get(DataComponents.ITEM_MODEL);
		Boolean r = WeaponText.isArcher(lines, model != null ? model.toString() : null, stack.getHoverName().getString());
		if (r != null) {
			lastKnownArcher = r;
			return r;
		}
		// Not a recognisable weapon (e.g. empty hand or a scroll): keep the last weapon's answer.
		return lastKnownArcher;
	}

	private static boolean lastKnownArcher;

	/**
	 * A Wynncraft weapon (class lore line or weapon model) or a vanilla bow. Right-click with a weapon
	 * is a spell click, so Use stays hidden for it; anything else in hand can be used.
	 */
	public static boolean isWeapon(ItemStack stack) {
		if (stack.isEmpty()) return false;
		if (stack == weaponCheckStack && weaponCheckLore == stack.get(DataComponents.LORE)) return weaponCheckResult;
		weaponCheckStack = stack;
		weaponCheckLore = stack.get(DataComponents.LORE);
		weaponCheckResult = checkWeapon(stack);
		return weaponCheckResult;
	}

	private static ItemStack weaponCheckStack = ItemStack.EMPTY;
	private static ItemLore weaponCheckLore;
	private static boolean weaponCheckResult;

	private static boolean checkWeapon(ItemStack stack) {
		if (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) return true;
		java.util.List<String> lines = new java.util.ArrayList<>();
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore != null) for (Component line : lore.lines()) lines.add(line.getString());
		var model = stack.get(DataComponents.ITEM_MODEL);
		return WeaponText.isArcher(lines, model != null ? model.toString() : null, "") != null;
	}

	/** Forces a re-check, e.g. after the item's lore arrives. */
	public static void invalidate() {
		lastStack = ItemStack.EMPTY;
	}
}
