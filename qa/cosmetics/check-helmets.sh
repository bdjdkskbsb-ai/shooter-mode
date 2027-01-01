#!/usr/bin/env bash
set -eu
cache=${1:-build/cache}
cp="build/libs/shootermode-0.2.1-survival-alpha.141.jar:$(cat "$cache/compile.cp")"
mkdir -p build/helmet-tests
javac -proc:none --release 17 -cp "$cp" -d build/helmet-tests qa/cosmetics/{HelmetRows,PackRows}.java
java -cp "build/helmet-tests:$cp" dev.shootermode.survival.HelmetRows
java -cp "build/helmet-tests:$cp" dev.shootermode.survival.PackRows
