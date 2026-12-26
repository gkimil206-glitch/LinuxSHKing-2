#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/build/tests"
rm -rf "$OUT" && mkdir -p "$OUT"
javac -Xlint:all -Werror -d "$OUT" \
  "$ROOT/app/src/main/java/com/linuxshking/Terminal.java" \
  "$ROOT/tests/TerminalTest.java"
java -cp "$OUT" TerminalTest
