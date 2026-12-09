package dev.wynnmobile.touch;

import dev.wynnmobile.Platform;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Minimal JNI binding for Linux abstract-namespace Unix sockets, which the JDK cannot address.
 * The native code (src/main/native/wmsock.c) uses raw syscalls only, so it loads on Android.
 */
public final class NativeSocket {
	private static Boolean loaded;

	private NativeSocket() {}

	public static synchronized boolean load() {
		if (loaded != null) return loaded;
		loaded = false;
		String arch = Platform.nativeArch();
		if (arch == null) return false;
		String res = "/natives/" + arch + "/libwmsock.so";
		try (InputStream in = NativeSocket.class.getResourceAsStream(res)) {
			if (in == null) return false;
			Path tmp = Files.createTempFile("libwmsock", ".so");
			Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
			tmp.toFile().setExecutable(true, true);
			System.load(tmp.toAbsolutePath().toString());
			tmp.toFile().deleteOnExit();
			loaded = true;
		} catch (IOException | UnsatisfiedLinkError e) {
			dev.wynnmobile.WynnMobile.LOGGER.warn("Could not load the touch socket helper: {}", e.toString());
		}
		return loaded;
	}

	/** Connects to an abstract socket. Returns an fd, or -errno. */
	static native int connect0(byte[] name);

	/** Returns bytes read, 0 at end of stream, or -errno. */
	static native int read0(int fd, byte[] buf, int off, int len);

	/** Returns bytes written or -errno. */
	static native int write0(int fd, byte[] buf, int off, int len);

	static native void close0(int fd);
}
