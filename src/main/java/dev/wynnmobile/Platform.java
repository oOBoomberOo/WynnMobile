package dev.wynnmobile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Detects whether we run inside an Android launcher (Amethyst, Zalith, Pojav and forks). */
public final class Platform {
	private static Boolean android;

	private Platform() {}

	public static boolean isAndroid() {
		if (android == null) {
			android = System.getenv("POJAV_NATIVEDIR") != null
				|| System.getenv("AMETHYST_RENDERER") != null
				|| System.getenv("TOUCH_CONTROLLER_PROXY_SOCKET") != null
				|| Files.exists(Path.of("/system/build.prop"));
		}
		return android;
	}

	public static boolean isAmethyst() {
		return System.getenv("AMETHYST_RENDERER") != null;
	}

	/** Zalith Launcher (2) sets this for every game it starts. */
	public static boolean isZalith() {
		return System.getenv("ZALITH_VERSION_CODE") != null;
	}

	/** Launcher name for messages to the player. */
	public static String launcherName() {
		if (isZalith()) return "Zalith Launcher";
		if (isAmethyst()) return "Amethyst";
		return "the launcher";
	}

	/** Folder name used inside the jar for our JNI helper, or null if unsupported. */
	public static String nativeArch() {
		String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
		return switch (arch) {
			case "aarch64", "arm64" -> "aarch64";
			case "arm", "armv7", "armv7l", "armeabi", "armeabi-v7a", "armhf", "armel" -> "armv7";
			case "amd64", "x86_64" -> "x86_64";
			default -> null;
		};
	}
}
