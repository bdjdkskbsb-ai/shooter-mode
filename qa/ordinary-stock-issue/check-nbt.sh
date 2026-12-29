#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
# Use the existing exact Forge 47.4.28 compilation classpath from build.py.
cp="${D4_MC_CP:?Set D4_MC_CP to the existing Forge compile classpath}"
"${JAVA_HOME:?Set JAVA_HOME to JDK 17}/bin/javac" --release 17 -proc:none -cp "$cp" -d "$classes" src/main/java/dev/shootermode/survival/IssueRootDelta.java qa/ordinary-stock-issue/IssueRootDeltaChecks.java
"$JAVA_HOME/bin/java" -cp "$classes:$cp" dev.shootermode.survival.IssueRootDeltaChecks
