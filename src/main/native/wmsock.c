/*
 * Tiny libc-free JNI helper used by WynnMobile on Android (Amethyst Launcher).
 * The JDK cannot connect to Linux abstract-namespace Unix sockets, which is how
 * Amethyst exposes multi-touch data (TouchController proxy protocol). This file
 * only uses raw syscalls so the same .so loads under Android's bionic linker
 * without needing the NDK. Functions return -errno on failure.
 */
#include <jni.h>

#if defined(__aarch64__)
#define NR_SOCKET 198
#define NR_CONNECT 203
#define NR_READ 63
#define NR_WRITE 64
#define NR_CLOSE 57
static long sys3(long n, long a, long b, long c) {
	register long x8 __asm__("x8") = n;
	register long x0 __asm__("x0") = a;
	register long x1 __asm__("x1") = b;
	register long x2 __asm__("x2") = c;
	__asm__ volatile("svc #0" : "+r"(x0) : "r"(x8), "r"(x1), "r"(x2) : "memory", "cc");
	return x0;
}
#elif defined(__arm__)
#define NR_SOCKET 281
#define NR_CONNECT 283
#define NR_READ 3
#define NR_WRITE 4
#define NR_CLOSE 6
static long sys3(long n, long a, long b, long c) {
	register long r7 __asm__("r7") = n;
	register long r0 __asm__("r0") = a;
	register long r1 __asm__("r1") = b;
	register long r2 __asm__("r2") = c;
	__asm__ volatile("svc #0" : "+r"(r0) : "r"(r7), "r"(r1), "r"(r2) : "memory", "cc");
	return r0;
}
#elif defined(__x86_64__)
#define NR_SOCKET 41
#define NR_CONNECT 42
#define NR_READ 0
#define NR_WRITE 1
#define NR_CLOSE 3
static long sys3(long n, long a, long b, long c) {
	long ret;
	__asm__ volatile("syscall" : "=a"(ret) : "a"(n), "D"(a), "S"(b), "d"(c) : "rcx", "r11", "memory", "cc");
	return ret;
}
#else
#error unsupported architecture
#endif

struct wm_sockaddr_un {
	unsigned short sun_family;
	char sun_path[108];
};

#define BUF 1024

JNIEXPORT jint JNICALL Java_dev_wynnmobile_touch_NativeSocket_connect0(JNIEnv *env, jclass cls, jbyteArray name) {
	(void) cls;
	jint len = (*env)->GetArrayLength(env, name);
	if (len <= 0 || len > 100) return -22; /* EINVAL */
	struct wm_sockaddr_un addr;
	char *p = (char *) &addr;
	for (unsigned i = 0; i < sizeof(addr); i++) p[i] = 0;
	addr.sun_family = 1; /* AF_UNIX */
	/* abstract namespace: leading NUL, then the name, no trailing NUL */
	(*env)->GetByteArrayRegion(env, name, 0, len, (jbyte *) (addr.sun_path + 1));
	long fd = sys3(NR_SOCKET, 1, 1 | 0x80000 /* SOCK_STREAM|SOCK_CLOEXEC */, 0);
	if (fd < 0) return (jint) fd;
	long r = sys3(NR_CONNECT, fd, (long) &addr, 2 + 1 + len);
	if (r < 0) {
		sys3(NR_CLOSE, fd, 0, 0);
		return (jint) r;
	}
	return (jint) fd;
}

JNIEXPORT jint JNICALL Java_dev_wynnmobile_touch_NativeSocket_read0(JNIEnv *env, jclass cls, jint fd, jbyteArray arr, jint off, jint len) {
	(void) cls;
	char buf[BUF];
	if (len > BUF) len = BUF;
	if (len <= 0) return 0;
	long r = sys3(NR_READ, fd, (long) buf, len);
	if (r > 0) (*env)->SetByteArrayRegion(env, arr, off, (jint) r, (const jbyte *) buf);
	return (jint) r;
}

JNIEXPORT jint JNICALL Java_dev_wynnmobile_touch_NativeSocket_write0(JNIEnv *env, jclass cls, jint fd, jbyteArray arr, jint off, jint len) {
	(void) cls;
	char buf[BUF];
	if (len > BUF) len = BUF;
	if (len <= 0) return 0;
	(*env)->GetByteArrayRegion(env, arr, off, len, (jbyte *) buf);
	return (jint) sys3(NR_WRITE, fd, (long) buf, len);
}

JNIEXPORT void JNICALL Java_dev_wynnmobile_touch_NativeSocket_close0(JNIEnv *env, jclass cls, jint fd) {
	(void) env; (void) cls;
	sys3(NR_CLOSE, fd, 0, 0);
}
