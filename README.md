# LinuxSHKing

Linux di Android lewat proot tanpa root: beberapa distro (Ubuntu dan Alpine), beberapa instance, riwayat perintah, tombol khusus, dan pemasangan alat (Python, Node.js, git, compiler).

## Status jujur

| Fitur | Status |
|---|---|
| Ubuntu dan Alpine di terminal | Ada. Butuh libproot.so arm64. |
| Beberapa instance (buat, ganti nama, hapus) | Ada. |
| Riwayat perintah, Tab, Esc, Ctrl+C, Ctrl+D | Ada. Ctrl+C belum selalu menghentikan program (tanpa PTY). |
| Salin file .exe ke instance | Ada dan diuji. |
| Menjalankan .exe lewat Wine | Hanya jika Wine arm64 sudah terpasang di rootfs. Wine tidak disertakan. |
| Desktop grafis (X server) | Belum. Butuh X server arm64 atau VNC. |
| Program layar penuh (vim, nano, top) | Belum. Butuh PTY. |

## Menjalankan .exe

Syarat: Wine untuk arm64 sudah ada di rootfs (`/usr/bin/wine` atau `/usr/bin/wine64`), dan program Windows yang dijalankan kompatibel dengan Wine di arm64 (biasanya lewat box64 atau FEX). Tanpa Wine, file tetap disalin ke `/root/Downloads`, tetapi tidak dijalankan.

Langkah:
1. Tekan Mulai pada instance.
2. Tekan "Jalankan .exe" dan pilih file dari HP.
3. File disalin ke `/root/Downloads/` di dalam instance. Jika Wine ada, perintah `wine '<path>'` dikirim ke shell.

## Keamanan

- Nama file dibersihkan dan hanya boleh `.exe`.
- Path di-quote dengan aman, dan ada tes injeksi shell.
- File di atas 2 GB ditolak.

## Build dan tes

    ./scripts/test.sh

Layar dan proot belum diuji di perangkat nyata.
