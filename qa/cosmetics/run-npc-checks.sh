#!/bin/sh
# Standalone cosmetic metadata checks only; no Minecraft runtime required.
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
TMP=$(mktemp -d)
trap 'rm -rf -- "$TMP"' EXIT HUP INT TERM
mkdir "$TMP/classes"
javac --release 17 -d "$TMP/classes" \
    "$ROOT/src/main/java/dev/shootermode/cosmetic/AppearancePreset.java" \
    "$ROOT/src/main/java/dev/shootermode/cosmetic/NpcAppearanceId.java" \
    "$ROOT/qa/cosmetics/NpcAppearanceIdChecks.java"
java -cp "$TMP/classes" NpcAppearanceIdChecks
