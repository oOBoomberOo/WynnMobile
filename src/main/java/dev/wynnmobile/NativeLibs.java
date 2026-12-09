package dev.wynnmobile;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

/** Extracts and loads the small JNI helpers bundled under /natives/<arch>/. */
public final class NativeLibs {
	private static final Map<String, Boolean> loaded = new HashMap<>();

	private NativeLibs() {}

	public static synchronized boolean load(String name) {
		Boolean prev = loaded.get(name);
		if (prev != null) return prev;
		boolean ok = false;
		String arch = Platform.nativeArch();
		if (arch != null) {
			String res = "/natives/" + arch + "/lib" + name + ".so";
			try (InputStream in = NativeLibs.class.getResourceAsStream(res)) {
				if (in != null) {
					Path tmp = Files.createTempFile("lib" + name, ".so");
					Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
					tmp.toFile().setExecutable(true, true);
					System.load(tmp.toAbsolutePath().toString());
					tmp.toFile().deleteOnExit();
					ok = true;
				}
			} catch (Throwable t) {
				WynnMobile.LOGGER.warn("Could not load native helper {}: {}", name, t.toString());
			}
		}
		loaded.put(name, ok);
		return ok;
	}
}
