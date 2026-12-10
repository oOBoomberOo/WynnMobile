package dev.wynnmobile.gui;

import dev.wynnmobile.WynnMobile;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;

/** Touch helpers inside menus: the phone keyboard for text screens, and inventory gestures. */
public final class GuiHelpers {
	private GuiHelpers() {}

	public static void register() {
		InventoryTouch.register();
		dev.wynnmobile.gui.wynntils.WynntilsTouch.register();
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!WynnMobile.isActive()) return;
			if (needsKeyboard(screen) && WynnMobile.proxy() != null) {
				WynnMobile.proxy().showKeyboard(true);
				ScreenEvents.remove(screen).register(s -> {
					if (WynnMobile.proxy() != null) WynnMobile.proxy().showKeyboard(false);
				});
			}
		});
	}

	private static boolean needsKeyboard(Screen screen) {
		return screen instanceof ChatScreen || screen instanceof AbstractSignEditScreen || screen instanceof AnvilScreen;
	}
}
