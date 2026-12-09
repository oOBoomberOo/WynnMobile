package dev.wynnmobile.gyro;

/** JNI binding to the NDK sensor API (src/main/native/wmgyro.c). */
final class NativeGyro {
	private NativeGyro() {}

	/** 1 = started, 0 = no gyroscope, negative = error. */
	static native int start0(int periodUs);

	static native void stop0();

	/** Fills values (4 per event: kind 1=gyro 2=accel, x, y, z) and times (ns). Returns count. */
	static native int read0(float[] values, long[] times, int max);
}
