package dev.wynnmobile.gui.wynntils;

import dev.wynnmobile.Actions;
import dev.wynnmobile.MC;
import dev.wynnmobile.WynnMobile;
import dev.wynnmobile.control.TouchHud;
import java.lang.reflect.Method;
import java.util.Collection;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/**
 * Tapping Wynntils' HUD overlays in game does what they show: the minimap opens the full map,
 * the territory overlays the guild map and the party list the party manager. One tap, one menu
 * opened. The content tracker covers a lot of the view, so a tap there passes through (aiming,
 * facing); holding it opens a small menu (Open, Untrack). The overlays are found through Wynntils' overlay
 * manager by name, so nothing breaks if Wynntils is missing or changes.
 */
public final class WynntilsHud {
	private static boolean looked, ok;
	private static Object overlayManager;
	private static Method getOverlays, isEnabled, isRendered, renderX, renderY, width, height;

	private WynntilsHud() {}

	private static boolean lookup() {
		if (looked) return ok;
		looked = true;
		try {
			Class<?> managers = Class.forName("com.wynntils.core.components.Managers");
			overlayManager = managers.getField("Overlay").get(null);
			getOverlays = overlayManager.getClass().getMethod("getOverlays");
			Class<?> overlay = Class.forName("com.wynntils.core.consumers.overlays.Overlay");
			isEnabled = overlayManager.getClass().getMethod("isEnabled", overlay);
			isRendered = overlay.getDeclaredMethod("isRendered");
			isRendered.setAccessible(true);
			renderX = overlay.getMethod("getRenderX");
			renderY = overlay.getMethod("getRenderY");
			width = overlay.getMethod("getWidth");
			height = overlay.getMethod("getHeight");
			ok = true;
		} catch (ClassNotFoundException e) {
			ok = false; // Wynntils is not installed
		} catch (ReflectiveOperationException | RuntimeException e) {
			WynnMobile.LOGGER.warn("Wynntils overlays not found; tapping them is off ({})", e.toString());
			ok = false;
		}
		return ok;
	}

	/** A tap in game at (x, y) in GUI coordinates. True when it hit an overlay that acts. */
	public static boolean tap(float x, float y) {
		String action = actionAt(x, y);
		if (action == null || action.equals("content")) return false; // the tracker only acts on hold
		try {
			return perform(action);
		} catch (ReflectiveOperationException | RuntimeException e) {
			WynnMobile.LOGGER.warn("Could not open the Wynntils menu ({})", e.toString());
			return false;
		}
	}

	/** A finger held still in game at (x, y). True when it opened a menu (on the content tracker). */
	public static boolean hold(float x, float y) {
		if (!"content".equals(actionAt(x, y))) return false;
		java.util.List<ActionSheet.Item> items = new java.util.ArrayList<>();
		items.add(new ActionSheet.Item("Open", () -> {
			try {
				perform("content");
			} catch (ReflectiveOperationException | RuntimeException e) {
				WynnMobile.LOGGER.warn("Could not open the content book ({})", e.toString());
			}
		}));
		items.add(new ActionSheet.Item("Untrack", WynntilsHud::untrack));
		var win = net.minecraft.client.Minecraft.getInstance().getWindow();
		sheet = new ActionSheet(null, items);
		sheet.place(x, y, win.getGuiScaledWidth(), win.getGuiScaledHeight());
		Actions.haptic();
		return true;
	}

	/** The menu a hold opened, while it is open. */
	private static ActionSheet sheet;

	public static boolean sheetOpen() {
		return sheet != null;
	}

	/**
	 * A finger went down while the menu is open: an entry runs it, anywhere else just closes the
	 * menu. Either way the touch is used up.
	 */
	public static void sheetTouch(float x, float y) {
		ActionSheet s = sheet;
		sheet = null;
		if (s == null) return;
		int i = s.itemAt(x, y);
		if (i >= 0) {
			s.items.get(i).run().run();
			Actions.haptic();
		}
	}

	public static void closeSheet() {
		sheet = null;
	}

	public static void render(GuiGraphics g) {
		if (sheet != null) sheet.render(g);
	}

	/** Stops tracking the content, as Wynntils' own "untrack"; opens the book if that is not there. */
	private static void untrack() {
		try {
			Object activity = Class.forName("com.wynntils.core.components.Models").getField("Activity").get(null);
			activity.getClass().getMethod("stopTracking").invoke(activity);
		} catch (ReflectiveOperationException | RuntimeException e) {
			WynnMobile.LOGGER.warn("Wynntils untrack not found, opening the content book ({})", e.toString());
			try {
				perform("content");
			} catch (ReflectiveOperationException | RuntimeException e2) {
				WynnMobile.LOGGER.warn("Could not open the content book ({})", e2.toString());
			}
		}
	}

	/** The action of the overlay under (x, y), or null. */
	private static String actionAt(float x, float y) {
		if (!lookup()) return null;
		try {
			for (Object o : (Collection<?>) getOverlays.invoke(overlayManager)) {
				String action = actionFor(o.getClass().getSimpleName());
				if (action == null || !(boolean) isEnabled.invoke(overlayManager, o) || !(boolean) isRendered.invoke(o)) continue;
				float ox = (float) renderX.invoke(o), oy = (float) renderY.invoke(o), ow = (float) width.invoke(o), oh = (float) height.invoke(o);
				if (x < ox || y < oy || x >= ox + ow || y >= oy + oh) continue;
				return action;
			}
		} catch (ReflectiveOperationException | RuntimeException e) {
			WynnMobile.LOGGER.warn("Could not check Wynntils overlays ({})", e.toString());
			ok = false;
		}
		return null;
	}

	private static String actionFor(String overlay) {
		return switch (overlay) {
			case "MinimapOverlay" -> "map";
			case "TerritoryOverlay", "TerritoryAttackTimerOverlay" -> "guildmap";
			case "PartyMembersOverlay" -> "party";
			case "ContentTrackerOverlay" -> "content";
			default -> null;
		};
	}

	private static boolean perform(String action) throws ReflectiveOperationException {
		Screen before = MC.screen();
		switch (action) {
			case "map" -> open("com.wynntils.screens.maps.MainMapScreen");
			case "guildmap" -> open("com.wynntils.screens.maps.GuildMapScreen");
			case "party" -> open("com.wynntils.screens.partymanagement.PartyManagementScreen");
			case "content" -> {
				// The same as Wynntils' "Open Content Book" key: opens it from the inventory.
				Class.forName("com.wynntils.utils.wynn.ContainerUtils").getMethod("openInventory", int.class)
					.invoke(null, Class.forName("com.wynntils.utils.wynn.InventoryUtils").getField("CONTENT_BOOK_SLOT_NUM").getInt(null));
			}
			default -> {
				return false;
			}
		}
		// The launcher also turns this touch into a click; it must not land on the new screen.
		if (MC.screen() != before) TouchHud.screenOpenedAt = System.currentTimeMillis();
		Actions.haptic();
		return true;
	}

	private static void open(String screenClass) throws ReflectiveOperationException {
		Screen s = (Screen) Class.forName(screenClass).getMethod("create").invoke(null);
		MC.setScreen(s);
	}
}
