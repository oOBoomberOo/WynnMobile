/*
 * Gyroscope + accelerometer reader for WynnMobile on Android, using the NDK sensor C API
 * from libandroid.so (a public system library). No libc and no math here: it only copies raw
 * events to Java, which does the integration. Linked against stub/libandroid.so at build time;
 * the real system library is used at run time.
 */
#include <jni.h>

typedef struct ASensorManager ASensorManager;
typedef struct ASensor ASensor;
typedef struct ASensorEventQueue ASensorEventQueue;
typedef struct ALooper ALooper;

typedef struct {
	int version;
	int sensor;
	int type;
	int reserved0;
	long long timestamp;
	union {
		float data[16];
		unsigned long long u64[8];
	};
	unsigned int flags;
	int reserved1[3];
} ASensorEvent;

ASensorManager *ASensorManager_getInstance(void);
const ASensor *ASensorManager_getDefaultSensor(ASensorManager *m, int type);
ASensorEventQueue *ASensorManager_createEventQueue(ASensorManager *m, ALooper *l, int ident, void *cb, void *data);
int ASensorEventQueue_enableSensor(ASensorEventQueue *q, const ASensor *s);
int ASensorEventQueue_disableSensor(ASensorEventQueue *q, const ASensor *s);
int ASensorEventQueue_setEventRate(ASensorEventQueue *q, const ASensor *s, int usec);
int ASensor_getMinDelay(const ASensor *s);
/* API 26+: enable with a rate and no batching in one call (what Java's registerListener does). Weak: may be missing. */
__attribute__((weak)) int ASensorEventQueue_registerSensor(ASensorEventQueue *q, const ASensor *s, int samplingPeriodUs, long long maxBatchReportLatencyUs);
long ASensorEventQueue_getEvents(ASensorEventQueue *q, ASensorEvent *events, unsigned long count);
ALooper *ALooper_prepare(int opts);

#define TYPE_ACCEL 1
#define TYPE_GYRO 4
#define TYPE_GRAVITY 9
#define TYPE_GAME_ROTATION_VECTOR 15
#define BATCH 32

static ASensorEventQueue *queue;
static const ASensor *gyro, *accel, *grav, *rotv;
static int enabled;

static void setRate(const ASensor *s, int periodUs) {
	int min = ASensor_getMinDelay(s);
	int p = periodUs > min ? periodUs : min;
	if (p <= 0) p = 10000;
	if (ASensorEventQueue_setEventRate(queue, s, p) < 0) {
		/* try a little slower before giving up */
		if (ASensorEventQueue_setEventRate(queue, s, p * 2) < 0) ASensorEventQueue_setEventRate(queue, s, 20000);
	}
}

/* Returns 1 when a gyroscope exists and is now enabled, 0 if there is none, negative on error. */
JNIEXPORT jint JNICALL Java_dev_wynnmobile_gyro_NativeGyro_start0(JNIEnv *env, jclass cls, jint periodUs) {
	(void) env; (void) cls;
	if (!queue) {
		ASensorManager *m = ASensorManager_getInstance();
		if (!m) return -1;
		gyro = ASensorManager_getDefaultSensor(m, TYPE_GYRO);
		accel = ASensorManager_getDefaultSensor(m, TYPE_ACCEL);
		grav = ASensorManager_getDefaultSensor(m, TYPE_GRAVITY); /* fused, steady "down"; may be missing */
		/* Android's fused, drift-corrected orientation (what Amethyst's own gyro uses). Preferred. */
		rotv = ASensorManager_getDefaultSensor(m, TYPE_GAME_ROTATION_VECTOR);
		if (!gyro && !rotv) return 0;
		ALooper *looper = ALooper_prepare(1 /* ALOOPER_PREPARE_ALLOW_NON_CALLBACKS */);
		queue = ASensorManager_createEventQueue(m, looper, 1, 0, 0);
		if (!queue) return -2;
	}
	if (!enabled && rotv && ASensorEventQueue_registerSensor) {
		int min = ASensor_getMinDelay(rotv);
		if (ASensorEventQueue_registerSensor(queue, rotv, periodUs > min ? periodUs : min, 0) >= 0) enabled = 2;
	}
	if (!enabled && rotv) {
		ASensorEventQueue_enableSensor(queue, rotv);
		/* Without a valid rate the queue stays at the default (as slow as 5 updates a second on
		   some phones), which makes aiming laggy and big turns ambiguous. Never ask for faster
		   than the sensor allows, or the request is refused. */
		setRate(rotv, periodUs);
		enabled = 2;
	}
	if (!enabled) {
		ASensorEventQueue_enableSensor(queue, gyro);
		setRate(gyro, periodUs);
		if (grav) {
			ASensorEventQueue_enableSensor(queue, grav);
			ASensorEventQueue_setEventRate(queue, grav, periodUs * 4);
		} else if (accel) {
			ASensorEventQueue_enableSensor(queue, accel);
			ASensorEventQueue_setEventRate(queue, accel, periodUs * 2);
		}
		enabled = 1;
	}
	return 1;
}

JNIEXPORT void JNICALL Java_dev_wynnmobile_gyro_NativeGyro_stop0(JNIEnv *env, jclass cls) {
	(void) env; (void) cls;
	if (queue && enabled == 2) {
		ASensorEventQueue_disableSensor(queue, rotv);
		enabled = 0;
	} else if (queue && enabled) {
		ASensorEventQueue_disableSensor(queue, gyro);
		if (grav) ASensorEventQueue_disableSensor(queue, grav);
		else if (accel) ASensorEventQueue_disableSensor(queue, accel);
		enabled = 0;
	}
}

/*
 * Copies up to `max` pending events. For event i: values[i*5] = 1 for gyro, 2 for accel, 3 for gravity, 4 for game rotation vector;
 * values[i*5+1..4] = data[0..3] (for the rotation vector: x, y, z, w); times[i] = timestamp in ns. Returns the number copied.
 */
JNIEXPORT jint JNICALL Java_dev_wynnmobile_gyro_NativeGyro_read0(JNIEnv *env, jclass cls, jfloatArray values, jlongArray times, jint max) {
	(void) cls;
	if (!queue || !enabled) return 0;
	ASensorEvent ev[BATCH];
	float out[BATCH * 5];
	long long ts[BATCH];
	jint total = 0;
	/* ASensorEventQueue_getEvents usually returns ONE event per call (one packet off the sensor
	 * socket), so keep calling until the queue is empty. Stopping early made events pile up
	 * faster than they were read: the camera lagged seconds behind and the queue overflowed. */
	while (total < max) {
		long want = max - total;
		if (want > BATCH) want = BATCH;
		long n = ASensorEventQueue_getEvents(queue, ev, (unsigned long) want);
		if (n <= 0) break;
		int k = 0;
		for (long i = 0; i < n; i++) {
			int kind = ev[i].type == TYPE_GYRO ? 1 : ev[i].type == TYPE_ACCEL ? 2 : ev[i].type == TYPE_GRAVITY ? 3
				: ev[i].type == TYPE_GAME_ROTATION_VECTOR ? 4 : 0;
			if (!kind) continue;
			out[k * 5] = (float) kind;
			out[k * 5 + 1] = ev[i].data[0];
			out[k * 5 + 2] = ev[i].data[1];
			out[k * 5 + 3] = ev[i].data[2];
			out[k * 5 + 4] = ev[i].data[3]; /* rotation vector: w, sent as-is (Amethyst uses all of event.values) */
			ts[k] = ev[i].timestamp;
			k++;
		}
		if (k > 0) {
			(*env)->SetFloatArrayRegion(env, values, total * 5, k * 5, out);
			(*env)->SetLongArrayRegion(env, times, total, k, (const jlong *) ts);
			total += k;
		}
	}
	return total;
}
