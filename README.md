<p align="center">
  <img src="docs/penguin.png" alt="LinuxSHKing" width="220">
</p>

<h1 align="center">LinuxSHKing</h1>

<p align="center">
  Linux sungguhan di Android, tanpa root.<br>
  Ubuntu dan Alpine berjalan lewat proot di dalam aplikasi.
</p>

---

## Apa itu LinuxSHKing

LinuxSHKing adalah aplikasi Android yang menjalankan distro Linux di dalam HP. Kamu tidak perlu root, tidak perlu PC, dan tidak perlu Termux.

Setiap distro dijalankan dari rootfs-nya sendiri lewat **proot**, jadi `apt`, `apk`, `python3`, dan `node` berjalan di dalam lingkungan Linux, bukan shell Android.

## Fitur

- **Dua distro**: Ubuntu 24.04 base dan Alpine 3.21 minirootfs (arm64).
- **Beberapa instance**: buat, ganti nama, dan hapus. Setiap instance punya folder dan file sendiri.
- **Pasang alat sekali klik**: Python 3, pip, Node.js, npm, git, compiler, dan curl.
- **Riwayat perintah**: panah atas dan bawah untuk perintah sebelumnya.
- **Tombol khusus**: Tab, Esc, Ctrl+C, dan Ctrl+D.
- **Jalankan .exe**: salin file `.exe` dari HP ke instance, lalu jalankan lewat Wine jika Wine sudah terpasang.

## Status

| Fitur | Status |
|---|---|
| Ubuntu dan Alpine di terminal | Tersedia. Butuh `libproot.so` arm64. |
| Beberapa instance | Tersedia |
| Riwayat perintah dan tombol khusus | Tersedia. Ctrl+C belum selalu menghentikan program. |
| Salin file `.exe` | Tersedia |
| Menjalankan `.exe` | Hanya jika Wine arm64 sudah terpasang di rootfs |
| Desktop grafis | Belum |
| vim, nano, top | Belum, butuh PTY |

## Syarat

- HP dengan prosesor **arm64** (`arm64-v8a`).
- Android 7.0 (API 24) atau lebih baru.
- Koneksi internet untuk unduhan pertama dan pemasangan alat.
- `libproot.so` (arm64) di `app/src/main/jniLibs/arm64-v8a/`. Lihat README di folder itu.

## Cara pakai

1. Buka LinuxSHKing, pilih distro di kolom **Baru**, lalu tekan **Baru**.
2. Pilih instance di daftar, lalu tekan **Mulai**. Rootfs diunduh dan dipasang otomatis saat pertama kali.
3. Tekan **Pasang alat** untuk Python, Node.js, dan git.
4. Ketik perintah seperti biasa:

```
python3 --version
node --version
apt-get update
```

## Cek library di APK

CI memeriksa APK setelah build (`scripts/verify_apk.py`). Kalau ada library proot yang kurang, build merah dan log menyebut nama filenya.

## Update cepat (Termux)

Satu perintah dari folder repo di Termux. Perintah ini menyiapkan library proot yang benar dan menyalin library dari Termux:

    bash scripts/fetch_termux_libs.sh
    git add -A && git commit -m "update" && git push -f origin main

## Build

Tes di komputer atau Termux:

```
./scripts/test.sh
```

APK debug dibuat otomatis oleh GitHub Actions setiap push ke `main`. Unduh di tab **Actions**, lalu bagian **Artifacts**.

Build lokal (butuh JDK 17 dan Android SDK):

```
./gradlew :app:assembleDebug
```

## Struktur

| Folder | Isi |
|---|---|
| `app/src/main/java/com/linuxshking/` | Kode aplikasi |
| `app/src/main/res/` | Ikon aplikasi (pinguin) |
| `app/src/main/jniLibs/` | Tempat `libproot.so` |
| `tests/` | Tes logika di komputer |
| `scripts/` | Script tes |
| `docs/` | Gambar untuk README |

## Keamanan

- Arsip rootfs tidak boleh menulis ke luar folder instance, termasuk lewat symlink.
- Metadata tar dibatasi 64 KB.
- Nama file `.exe` dibersihkan dan dikutip dengan aman sebelum dijalankan.
- Unduhan hanya lewat HTTPS.

## Batasan

- Belum diuji di perangkat nyata. Tampilan, dialog, dan proot perlu dicoba langsung.
- Desktop grafis dan program layar penuh belum tersedia.
- Wine dan box64 tidak disertakan.

## Lisensi

Belum ditentukan.
