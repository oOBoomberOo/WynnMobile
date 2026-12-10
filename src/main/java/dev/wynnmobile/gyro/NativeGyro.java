package dev.wynnmobile.gyro;

/** JNI binding to the NDK sensor API (src/main/native/wmgyro.c). */
final class NativeGyro {
	private NativeGyro() {}

	/** 1 = started, 0 = no gyroscope, negative = error. */
	static native int start0(int periodUs);

	static native void stop0();

	/** Fills values (5 per event: kind, then the sensor's data[0..3]) and times (ns); drains the whole queue. Returns count. */
	static native int read0(float[] values, long[] times, int max);
}
