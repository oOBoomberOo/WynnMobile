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
		if (stack == lastStack) return lastResult;
		lastStack = stack;
		lastResult = detect(stack);
		return lastResult;
	}

	private static boolean detect(ItemStack stack) {
		if (stack.isEmpty()) return false;
		if (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) return true;
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore != null) {
			for (Component line : lore.lines()) {
				String s = line.getString();
				if (s.contains("Class Req")) return s.contains("Archer") || s.contains("Hunter");
			}
		}
		String name = stack.getHoverName().getString().toLowerCase(java.util.Locale.ROOT);
		return name.contains("bow");
	}
}
