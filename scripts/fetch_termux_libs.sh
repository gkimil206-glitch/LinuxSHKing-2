#!/usr/bin/env bash
# Jalankan di Termux dari folder repo. Mengambil library yang dibutuhkan proot dari Termux,
# memperbaiki nama dependensinya, lalu menaruhnya di app/src/main/jniLibs/arm64-v8a.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DST="$ROOT/app/src/main/jniLibs/arm64-v8a"
mkdir -p "$DST"
PREFIX_LIB="${PREFIX:-/data/data/com.termux/files/usr}/lib"

# 1. proot: pakai yang sudah ada di repo, atau ambil dari Termux
if [ ! -f "$DST/libproot.so" ]; then
  cp "${PREFIX:-/data/data/com.termux/files/usr}/bin/proot" "$DST/libproot.so"
fi
python3 "$ROOT/scripts/patch_soname.py" "$DST/libproot.so"

# 2. libtalloc: nama harus .so agar ikut APK
if [ -f "$PREFIX_LIB/libtalloc.so.2" ]; then
  cp "$PREFIX_LIB/libtalloc.so.2" "$DST/libtalloc.so"
fi
rm -f "$DST/libtalloc.so.2"

# 3. libandroid-shmem
if [ -f "$PREFIX_LIB/libandroid-shmem.so" ]; then
  cp "$PREFIX_LIB/libandroid-shmem.so" "$DST/libandroid-shmem.so"
fi

# 4. loader (opsional)
if [ ! -f "$DST/libproot-loader.so" ] && [ -f "${PREFIX:-/data/data/com.termux/files/usr}/libexec/proot/loader" ]; then
  cp "${PREFIX:-/data/data/com.termux/files/usr}/libexec/proot/loader" "$DST/libproot-loader.so"
fi

python3 "$ROOT/scripts/check_native.py" "$DST"
