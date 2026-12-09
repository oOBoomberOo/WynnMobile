package dev.wynnmobile.touch;

import dev.wynnmobile.NativeLibs;


/**
 * Minimal JNI binding for Linux abstract-namespace Unix sockets, which the JDK cannot address.
 * The native code (src/main/native/wmsock.c) uses raw syscalls only, so it loads on Android.
 */
public final class NativeSocket {
	private NativeSocket() {}

	public static boolean load() {
		return NativeLibs.load("wmsock");
	}

	/** Connects to an abstract socket. Returns an fd, or -errno. */
	static native int connect0(byte[] name);

	/** Returns bytes read, 0 at end of stream, or -errno. */
	static native int read0(int fd, byte[] buf, int off, int len);

	/** Returns bytes written or -errno. */
	static native int write0(int fd, byte[] buf, int off, int len);

	static native void close0(int fd);
}
