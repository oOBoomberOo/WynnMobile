package dev.wynnmobile.gui;

import dev.wynnmobile.WynnMobile;
import dev.wynnmobile.mixin.ContainerScreenInvoker;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;

/** Touch helpers inside menus: a sticky Shift for quick-moving stacks, a Drop mode and a close button. */
public final class GuiHelpers {
	public static boolean shiftLock;
	public static boolean dropMode;

	private GuiHelpers() {}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!WynnMobile.isActive()) return;
			if (screen instanceof AbstractContainerScreen<?>) {
				shiftLock = false;
				dropMode = false;
				addContainerButtons(screen, width);
			}
			if (needsKeyboard(screen) && WynnMobile.proxy() != null) {
				WynnMobile.proxy().showKeyboard(true);
				ScreenEvents.remove(screen).register(s -> {
					if (WynnMobile.proxy() != null) WynnMobile.proxy().showKeyboard(false);
				});
			}
			if (screen instanceof AbstractContainerScreen<?>) {
				//? if >=1.21.9 {
				ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
					double mx = event.x(), my = event.y();
				//?} else {
				/*ScreenMouseEvents.allowMouseClick(screen).register((s, mx, my, button) -> {
				*///?}
					if (!dropMode) return true;
					ContainerScreenInvoker inv = (ContainerScreenInvoker) s;
					//? if >=26.4 {
					/*var widget = inv.wynnmobile$getHoveredSlotWidget();
					if (widget == null || !widget.slot().hasItem()) return true;
					widget.clickSlot(ClickType.THROW);
					*///?} else {
					Slot slot = inv.wynnmobile$getHoveredSlot(mx, my);
					if (slot == null || !slot.hasItem()) return true;
					inv.wynnmobile$slotClicked(slot, slot.index, 0, ClickType.THROW);
					//?}
					return false;
				});
			}
		});
	}

	private static boolean needsKeyboard(Screen screen) {
		return screen instanceof ChatScreen || screen instanceof AbstractSignEditScreen || screen instanceof AnvilScreen;
	}

	private static void addContainerButtons(Screen screen, int width) {
		int w = 58, h = 20, x = width - w - 4;
		Button shift = Button.builder(shiftLabel(), b -> {
			shiftLock = !shiftLock;
			b.setMessage(shiftLabel());
		}).bounds(x, 4, w, h).build();
		Button drop = Button.builder(dropLabel(), b -> {
			dropMode = !dropMode;
			b.setMessage(dropLabel());
		}).bounds(x, 4 + h + 3, w, h).build();
		Button close = Button.builder(Component.literal("Close"), b -> screen.onClose()).bounds(x, 4 + 2 * (h + 3), w, h).build();
		Screens.getButtons(screen).add(shift);
		Screens.getButtons(screen).add(drop);
		Screens.getButtons(screen).add(close);
	}

	private static Component shiftLabel() {
		return Component.literal(shiftLock ? "§aShift: ON" : "Shift: off");
	}

	private static Component dropLabel() {
		return Component.literal(dropMode ? "§cDrop: ON" : "Drop: off");
	}
}
