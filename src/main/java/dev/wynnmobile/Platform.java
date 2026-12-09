package dev.wynnmobile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Detects whether we run inside an Android launcher (Amethyst / Pojav and forks). */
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
