#!/bin/sh
# Rebuilds the bundled Android JNI helpers. Needs clang + lld; no NDK required.
set -e
cd "$(dirname "$0")"
JDK_INC="${JDK_INC:-/usr/lib/jvm/java-21-openjdk-amd64/include}"
OUT=../resources/natives
for t in aarch64:aarch64-linux-android21 armv7:armv7a-linux-androideabi21 x86_64:x86_64-linux-android21; do
	name=${t%%:*}; triple=${t#*:}
	mkdir -p "$OUT/$name"
	clang --target="$triple" -O2 -fPIC -shared -nostdlib -ffreestanding -fno-builtin \
		-fno-stack-protector -fvisibility=default -Istub -I"$JDK_INC" -I"$JDK_INC/linux" \
		-fuse-ld=lld -Wl,--hash-style=both -Wl,-z,noexecstack -Wl,-soname,libwmsock.so \
		-o "$OUT/$name/libwmsock.so" wmsock.c
done
