#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
jar="$(find build/libs -maxdepth 1 -name 'shootermode-*.jar' -print -quit)"
test -f "$jar"
"$JAVA_HOME/bin/javac" -proc:none --release 17 -cp "$jar" -d "$classes" qa/alpha78-inventory/SearchChecks.java
"$JAVA_HOME/bin/java" -cp "$classes:$jar" dev.shootermode.survival.pack.SearchChecks
