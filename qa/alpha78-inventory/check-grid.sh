#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
mkdir -p build
classes=$(mktemp -d "build/inventory-grid.XXXXXX")
src=src/main/java/dev/shootermode/survival
"${JAVA_HOME:?Set JAVA_HOME to JDK 17}/bin/javac" -proc:none --release 17 -d "$classes" \
    "$src/pack/PackGridRules.java" "$src/WarehouseGrid.java" qa/alpha78-inventory/GridChecks.java
"$JAVA_HOME/bin/java" -cp "$classes" dev.shootermode.survival.pack.GridChecks
