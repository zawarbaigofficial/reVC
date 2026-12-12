#!/usr/bin/env bash
# Builds a static libmpg123 for the Android ABIs used by the APK.
# Needs ANDROID_NDK_HOME (or ANDROID_NDK_ROOT) to point at the NDK.
set -euo pipefail

VERSION=1.32.6
NDK=${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}
if [ -z "$NDK" ] || [ ! -d "$NDK" ]; then
    echo "ANDROID_NDK_HOME is not set" >&2
    exit 1
fi

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
OUT="$ROOT/prebuilt/mpg123"
WORK=${WORK_DIR:-/tmp/revc-mpg123}

TOOLCHAIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64"
API=24

mkdir -p "$WORK"
if [ ! -d "$WORK/mpg123-$VERSION" ]; then
    curl -sSL "https://www.mpg123.de/download/mpg123-${VERSION}.tar.bz2" |
        tar xj -C "$WORK"
fi

for ABI in armeabi-v7a arm64-v8a; do
    case "$ABI" in
        armeabi-v7a)
            HOST=arm-linux-androideabi
            CLANG=armv7a-linux-androideabi
            ;;
        arm64-v8a)
            HOST=aarch64-linux-android
            CLANG=aarch64-linux-android
            ;;
        *)
            echo "Unknown ABI $ABI" >&2
            exit 1
            ;;
    esac

    SRC="$WORK/build-$ABI"
    rm -rf "$SRC"
    cp -a "$WORK/mpg123-$VERSION" "$SRC"

    echo "== Building libmpg123 for $ABI"
    (
        cd "$SRC"
        CC="$TOOLCHAIN/bin/${CLANG}${API}-clang" \
        CXX="$TOOLCHAIN/bin/${CLANG}${API}-clang++" \
        AR="$TOOLCHAIN/bin/llvm-ar" \
        RANLIB="$TOOLCHAIN/bin/llvm-ranlib" \
        STRIP="$TOOLCHAIN/bin/llvm-strip" \
        ./configure \
            --host="$HOST" \
            --prefix="$OUT/$ABI" \
            --disable-shared \
            --enable-static \
            --disable-lfs \
            --with-cpu=generic \
            --disable-messages > "configure-$ABI.log" 2>&1
        make -j"$(nproc)" > "make-$ABI.log" 2>&1
        make install > "install-$ABI.log" 2>&1
    )
    echo "== Done: $OUT/$ABI/lib/libmpg123.a"
done
