package dev.wynnmobile.combat;

/** Pure text checks for Wynncraft weapons, kept free of Minecraft classes so they can be tested. */
public final class WeaponText {
	private WeaponText() {}

	/** Archer (true), another class (false) or unknown (null), from lore lines, model id and name. */
	public static Boolean isArcher(Iterable<String> loreLines, String modelId, String name) {
		for (String s : loreLines) {
			// Wynncraft 2.x: "Class Type: Archer/Hunter" (older: "Class Req: Archer/Hunter")
			if (s.contains("Class Type") || s.contains("Class Req")) {
				return s.contains("Archer") || s.contains("Hunter");
			}
		}
		if (modelId != null) {
			String m = modelId.toLowerCase(java.util.Locale.ROOT);
			if (m.matches(".*(^|[/:_])(cross)?bow([/_.]|$).*")) return true;
			if (m.matches(".*(^|[/:_])(spear|wand|dagger|relik)([/_.]|$).*")) return false;
		}
		String n = name.toLowerCase(java.util.Locale.ROOT);
		if (n.matches(".*\\b(cross)?bow\\b.*")) return true;
		return null;
	}

}
