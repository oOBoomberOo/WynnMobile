package dev.wynnmobile.gui.wynntils;

import dev.wynnmobile.WynnMobile;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;

/**
 * Touch for Wynntils' map screens (main map, guild map, waypoint creation, seaskipper, territory
 * management): drag pans, pinch zooms around the fingers, double tap zooms in, and a hold opens
 * the map's actions by name. Panning and zooming change the map's own view fields, found by name;
 * if a Wynntils update renames them, panning falls back to the map's mouse dragging.
 */
final class MapTouch {
	static final String MAP = "com.wynntils.screens.maps.AbstractMapScreen";

	private static boolean looked, ok;
	private static Field zoomLevel, zoomScale, mapCenterX, mapCenterZ, centerX, centerZ, hovered, mapMode;
	private static Method setZoom, setCenter, overZoomHandle;
	private static float maxZoom = -1;

	private MapTouch() {}

	static boolean isMap(Screen s) {
		if (!Wynntils.extendsClass(s, MAP)) return false;
		// Territory management is a list until switched to its map view.
		Boolean list = territoryList(s);
		return list == null || !list;
	}

	private static Boolean territoryList(Screen s) {
		if (!s.getClass().getName().endsWith("TerritoryManagementScreen")) return null;
		try {
			Field f = s.getClass().getDeclaredField("mapMode");
			f.setAccessible(true);
			return !f.getBoolean(s);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return null;
		}
	}

	private static boolean lookup() {
		if (looked) return ok;
		looked = true;
		try {
			Class<?> c = Class.forName(MAP);
			zoomLevel = field(c, "zoomLevel");
			zoomScale = field(c, "zoomRenderScale");
			mapCenterX = field(c, "mapCenterX");
			mapCenterZ = field(c, "mapCenterZ");
			centerX = field(c, "centerX");
			centerZ = field(c, "centerZ");
			hovered = field(c, "hovered");
			setZoom = c.getDeclaredMethod("setZoomLevel", float.class);
			setZoom.setAccessible(true);
			setCenter = c.getDeclaredMethod("updateMapCenter", float.class, float.class);
			setCenter.setAccessible(true);
			try {
				overZoomHandle = c.getDeclaredMethod("isMouseOverZoomHandle", double.class, double.class);
				overZoomHandle.setAccessible(true);
			} catch (NoSuchMethodException ignored) {
				// optional
			}
			ok = true;
		} catch (ReflectiveOperationException | RuntimeException e) {
			WynnMobile.LOGGER.warn("Wynntils map view not found; map pinch zoom is off ({})", e.toString());
			ok = false;
		}
		return ok;
	}

	private static Field field(Class<?> c, String name) throws NoSuchFieldException {
		Field f = c.getDeclaredField(name);
		f.setAccessible(true);
		return f;
	}

	static boolean canControl() {
		return lookup();
	}

	static boolean overZoomHandle(Screen s, double x, double y) {
		if (!lookup() || overZoomHandle == null) return false;
		try {
			return (boolean) overZoomHandle.invoke(s, x, y);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return false;
		}
	}

	// ---- View --------------------------------------------------------------------------

	static float scale(Screen s) {
		try {
			return zoomScale.getFloat(s);
		} catch (ReflectiveOperationException e) {
			return 1;
		}
	}

	static float zoom(Screen s) {
		try {
			return zoomLevel.getFloat(s);
		} catch (ReflectiveOperationException e) {
			return 1;
		}
	}

	/** The world X and Z under a screen point. */
	static double[] worldAt(Screen s, double x, double y) {
		try {
			float sc = zoomScale.getFloat(s);
			return new double[] {(x - centerX.getFloat(s)) / sc + mapCenterX.getFloat(s), (y - centerZ.getFloat(s)) / sc + mapCenterZ.getFloat(s)};
		} catch (ReflectiveOperationException e) {
			return new double[] {0, 0};
		}
	}

	static void pan(Screen s, double dx, double dy) {
		try {
			float sc = zoomScale.getFloat(s);
			setCenter.invoke(s, (float) (mapCenterX.getFloat(s) - dx / sc), (float) (mapCenterZ.getFloat(s) - dy / sc));
		} catch (ReflectiveOperationException | RuntimeException e) {
			ok = false;
		}
	}

	/** Zooms to a level, keeping the world point (wx, wz) under the screen point (ax, ay). */
	static void zoomAround(Screen s, float level, double ax, double ay, double wx, double wz) {
		try {
			setZoom.invoke(s, level);
			float sc = zoomScale.getFloat(s);
			setCenter.invoke(s, (float) (wx - (ax - centerX.getFloat(s)) / sc), (float) (wz - (ay - centerZ.getFloat(s)) / sc));
		} catch (ReflectiveOperationException | RuntimeException e) {
			ok = false;
		}
	}

	/** The zoom level whose scale is closest to the given one (levels map to scales monotonically). */
	static float levelForScale(Screen s, float target) {
		try {
			float before = zoomLevel.getFloat(s);
			if (maxZoom < 0) {
				setZoom.invoke(s, 10_000f);
				maxZoom = zoomLevel.getFloat(s);
			}
			float lo = 1, hi = maxZoom;
			setZoom.invoke(s, lo);
			boolean rising = true;
			float sLo = zoomScale.getFloat(s);
			setZoom.invoke(s, hi);
			if (zoomScale.getFloat(s) < sLo) rising = false;
			for (int i = 0; i < 24; i++) {
				float mid = (lo + hi) / 2;
				setZoom.invoke(s, mid);
				boolean below = zoomScale.getFloat(s) < target;
				if (below == rising) lo = mid; else hi = mid;
			}
			setZoom.invoke(s, before);
			return (lo + hi) / 2;
		} catch (ReflectiveOperationException | RuntimeException e) {
			return zoom(s);
		}
	}

	// ---- Hold menu ---------------------------------------------------------------------

	private static Object hoveredPoi(Screen s) {
		if (!lookup()) return null;
		try {
			return hovered.get(s);
		} catch (ReflectiveOperationException e) {
			return null;
		}
	}

	private static boolean is(Object o, String simpleName) {
		for (Class<?> c = o == null ? null : o.getClass(); c != null; c = c.getSuperclass()) {
			if (c.getSimpleName().equals(simpleName)) return true;
		}
		return false;
	}

	/** Named actions for a hold at (x, y), the same clicks the map's help lists for a mouse. */
	static List<ActionSheet.Item> actions(Screen s, double x, double y) {
		List<ActionSheet.Item> out = new ArrayList<>();
		String name = s.getClass().getSimpleName();
		Object poi = hoveredPoi(s);
		switch (name) {
			case "MainMapScreen" -> {
				if (is(poi, "WaypointPoi")) {
					add(out, s, x, y, "Remove compass marker", ScreenInput.LEFT, 0);
				} else if (poi != null && !is(poi, "TerritoryPoi")) {
					add(out, s, x, y, "Set compass here", ScreenInput.LEFT, 0);
					add(out, s, x, y, "Add another compass marker", ScreenInput.LEFT, ScreenInput.SHIFT);
					if (is(poi, "CustomPoi")) {
						add(out, s, x, y, "Edit waypoint", ScreenInput.MIDDLE, ScreenInput.SHIFT);
						add(out, s, x, y, "Delete waypoint", ScreenInput.MIDDLE, ScreenInput.ALT);
					}
				} else {
					add(out, s, x, y, "Set compass here", ScreenInput.MIDDLE, 0);
					add(out, s, x, y, "Create waypoint here", ScreenInput.MIDDLE, ScreenInput.SHIFT);
				}
				add(out, s, x, y, "Center on me", ScreenInput.RIGHT, 0);
				add(out, s, x, y, "Center on compass", ScreenInput.RIGHT, ScreenInput.SHIFT);
			}
			case "GuildMapScreen" -> {
				if (is(poi, "WaypointPoi")) add(out, s, x, y, "Remove compass marker", ScreenInput.LEFT, 0);
				if (is(poi, "TerritoryPoi")) add(out, s, x, y, "Manage territory", ScreenInput.RIGHT, ScreenInput.SHIFT);
				add(out, s, x, y, "Set compass here", ScreenInput.MIDDLE, 0);
				add(out, s, x, y, "Add another compass marker", ScreenInput.MIDDLE, ScreenInput.SHIFT);
				add(out, s, x, y, "Center on me", ScreenInput.RIGHT, 0);
			}
			case "PoiCreationScreen" -> add(out, s, x, y, "Put waypoint here", ScreenInput.MIDDLE, 0);
			default -> {
				return null; // other maps: the generic menu
			}
		}
		return out;
	}

	private static void add(List<ActionSheet.Item> out, Screen s, double x, double y, String label, int button, int mods) {
		Object poi = hoveredPoi(s);
		out.add(new ActionSheet.Item(label, () -> {
			// The finger has since moved to the menu; the map acts on what was under the hold.
			try {
				if (ok) hovered.set(s, poi);
			} catch (ReflectiveOperationException | RuntimeException ignored) {
				// the click still goes to the right place
			}
			ScreenInput.click(s, x, y, button, mods);
		}));
	}
}
