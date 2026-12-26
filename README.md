# LinuxSHKing

Terminal Linux asli di Android: Ubuntu base (arm64) dijalankan lewat proot, tanpa root.

## Cara kerja

1. Saat pertama dibuka, aplikasi mengunduh rootfs Ubuntu base arm64 dari cdimage.ubuntu.com (sekitar 30 MB).
2. Arsip diekstrak sendiri oleh aplikasi (`TarExtractor`), bukan lewat `tar` sistem.
3. Shell dijalankan lewat `libproot.so`: `proot -0 -r ubuntu /usr/bin/env -i ... /bin/bash --login -i`.
4. Perintah yang diketik dikirim ke bash lewat pipe.

## Yang harus disiapkan

- `libproot.so` (arm64) dan opsional `libproot-loader.so` di `app/src/main/jniLibs/arm64-v8a/`. Lihat README di folder itu.
- HP arm64 (`arm64-v8a`), Android 7.0 (API 24) atau lebih baru.

## Batasan jujur

- Tanpa PTY: program layar penuh (vim, top, nano) belum berfungsi dengan baik. Perintah biasa, `apt`, `python3`, `gcc` bisa dipakai.
- Versi rootfs di `MainActivity.ROOTFS_URL` harus masih tersedia di server Ubuntu.
- Belum diuji di perangkat nyata.

## Struktur

- `TarExtractor.java`: pengekstrak tar.gz (ustar, GNU longname, pax).
- `RootfsInstaller.java`: unduh dan pasang rootfs.
- `ProotCommand.java`: menyusun perintah proot.
- `LinuxSession.java`: sesi shell lewat pipe.
- `TerminalText.java`: pembersih kode warna ANSI.
- `MainActivity.java`: layar terminal.
- `tests/`: tes logika di host. Jalankan `./scripts/test.sh`.
