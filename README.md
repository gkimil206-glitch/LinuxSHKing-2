# LinuxSHKing

Aplikasi terminal Linux untuk Android, dengan tampilan gaya Termux dan prompt gaya Ubuntu.

## Fitur

- Terminal dengan prompt `user@linuxshking:~$`.
- Banner ASCII Linux (pinguin Tux) saat dibuka.
- Perintah bawaan: `help`, `clear`, `pwd`, `cd`, `whoami`, `uname`, `exit`.
- Perintah lain dijalankan lewat shell sistem Android.
- Folder kerja di `files/home` aplikasi.

## Batasan

- Shell yang dipakai adalah shell Android (`/system/bin/sh`), bukan Ubuntu. Paket `apt` tidak tersedia.
- Untuk Ubuntu sungguhan perlu proot dan rootfs, yang belum ada di proyek ini.

## Struktur

- `app/src/main/java/com/linuxshking/Terminal.java`: logika terminal (murni Java, tanpa Android).
- `app/src/main/java/com/linuxshking/MainActivity.java`: layar terminal.
- `tests/TerminalTest.java`: tes logika terminal.
- `scripts/test.sh`: jalankan tes.

## Build

Tes di host:

    ./scripts/test.sh

APK debug (butuh Android SDK dan JDK 17):

    gradle wrapper --gradle-version 8.2
    ./gradlew :app:assembleDebug

Hasil di `app/build/outputs/apk/debug/`.

CI di GitHub Actions menjalankan tes lalu membuat APK debug.
