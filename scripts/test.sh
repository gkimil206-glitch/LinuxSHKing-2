#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/build/tests"
rm -rf "$OUT" && mkdir -p "$OUT"
SRC="$ROOT/app/src/main/java/com/linuxshking"
javac -Xlint:all -Werror -d "$OUT" \
  "$SRC/TarExtractor.java" "$SRC/RootfsInstaller.java" \
  "$SRC/Distro.java" "$SRC/ProotCommand.java" "$SRC/LinuxSession.java" "$SRC/TerminalText.java" "$SRC/InstanceStore.java" "$SRC/CommandHistory.java" "$SRC/ControlKeys.java" "$SRC/ExeLauncher.java" "$SRC/AnsiFilter.java" \
  "$ROOT/tests/TarExtractorTest.java" "$ROOT/tests/RootfsInstallerTest.java" \
  "$ROOT/tests/LinuxSessionTest.java" "$ROOT/tests/UiLogicTest.java" "$ROOT/tests/ExeLauncherTest.java" "$ROOT/tests/SafetyTest.java"
java -cp "$OUT" TarExtractorTest
java -cp "$OUT" RootfsInstallerTest
java -cp "$OUT" LinuxSessionTest
java -cp "$OUT" UiLogicTest
java -cp "$OUT" ExeLauncherTest
python3 "$ROOT/tests/make_evil_tar.py" "$OUT/evil.tar"
java -cp "$OUT" SafetyTest "$OUT/evil.tar"
python3 "$ROOT/scripts/check_native.py" "$ROOT/app/src/main/jniLibs/arm64-v8a" || echo "(catatan: library proot belum lengkap, lihat pesan di atas)"
