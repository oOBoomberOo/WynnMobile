package dev.wynnmobile.gui;

import dev.wynnmobile.WynnMobile;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;

/** Touch helpers inside menus: the phone keyboard for text screens, and inventory gestures. */
public final class GuiHelpers {
	private GuiHelpers() {}

	public static void register() {
		InventoryTouch.register();
		dev.wynnmobile.gui.wynntils.WynntilsTouch.register();
		ChatTouch.register();
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!WynnMobile.isActive()) return;
			// Chat brings up its own keyboard (ChatTouch). Other boxes bring it up when tapped.
			if (screen instanceof AbstractSignEditScreen || screen instanceof AnvilScreen) {
				TextSync.show(screen);
				ScreenEvents.remove(screen).register(TextSync::hide);
			}
		});
	}
}
