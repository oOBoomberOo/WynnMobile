#!/bin/sh
# Rebuilds the bundled Android JNI helpers. Needs clang + lld; no NDK required.
set -e
cd "$(dirname "$0")"
JDK_INC="${JDK_INC:-/usr/lib/jvm/java-21-openjdk-amd64/include}"
OUT=../resources/natives
CFLAGS="-O2 -fPIC -shared -nostdlib -ffreestanding -fno-builtin -fno-stack-protector -fvisibility=default -Istub -I$JDK_INC -I$JDK_INC/linux -fuse-ld=lld -Wl,--hash-style=both -Wl,-z,noexecstack"
for t in aarch64:aarch64-linux-android21 armv7:armv7a-linux-androideabi21 x86_64:x86_64-linux-android21; do
	name=${t%%:*}; triple=${t#*:}
	mkdir -p "$OUT/$name" "build/$name"
	clang --target="$triple" $CFLAGS -Wl,-soname,libwmsock.so -o "$OUT/$name/libwmsock.so" wmsock.c
	# Stub libandroid.so only so the linker records the dependency; Android provides the real one.
	clang --target="$triple" $CFLAGS -Wl,-soname,libandroid.so -o "build/$name/libandroid.so" stub/libandroid_stub.c
	clang --target="$triple" $CFLAGS -Wl,-soname,libwmgyro.so -L"build/$name" -landroid -o "$OUT/$name/libwmgyro.so" wmgyro.c
done
