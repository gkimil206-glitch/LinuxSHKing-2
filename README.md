# LinuxSHKing

Linux sungguhan di Android lewat proot, tanpa root. Pilih distro lalu jalankan shell di dalamnya.

## Distro

- Ubuntu 24.04 base (arm64): bash, apt.
- Alpine 3.21 minirootfs (arm64): sh (busybox), apk.

Setiap distro disimpan di folder sendiri, jadi bisa dipakai berdampingan.

## Pasang alat

Tombol "Pasang alat" mengirim perintah ke distro yang sedang jalan:

- Ubuntu: python3, pip, venv, nodejs, npm, git, build-essential, curl.
- Alpine: python3, pip, nodejs, npm, git, build-base, curl.

Butuh internet di HP.

## Yang harus disiapkan

- `libproot.so` (arm64) dan opsional `libproot-loader.so` di `app/src/main/jniLibs/arm64-v8a/`.
- HP arm64, Android 7.0 (API 24) atau lebih baru.

## Batasan jujur

- Tanpa PTY: program layar penuh (vim, nano, top) belum berfungsi dengan baik.
- Versi rootfs (URL) di `Distro.java` harus masih tersedia di server distro. Cek jika unduhan gagal.
- Belum diuji di perangkat nyata.

## Tes

    ./scripts/test.sh
