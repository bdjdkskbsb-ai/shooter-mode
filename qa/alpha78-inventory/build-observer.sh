#!/bin/bash
# Optional observer for disposable offline Forge test profiles. Never included by build.py.
set -euo pipefail
cd "$(dirname "$0")/../.."
classes=$(mktemp -d "build/inventory-observer.XXXXXX")
mkdir -p "$classes/META-INF"
cat > "$classes/META-INF/mods.toml" <<'TOML'
modLoader="javafml"
loaderVersion="[47,)"
license="All rights reserved"
[[mods]]
modId="inventoryqa"
version="1.0"
displayName="Inventory QA Observer"
TOML
printf '%s\n' '{"pack":{"pack_format":15,"description":"QA observer"}}' > "$classes/pack.mcmeta"
"${JAVA_HOME:?Set JAVA_HOME to JDK 17}/bin/javac" -proc:none --release 17 -cp "$(cat build/cache/compile.cp)" \
    -d "$classes" qa/alpha78-inventory/InventoryObserver.java
"$JAVA_HOME/bin/jar" --create --file build/inventoryqa.jar -C "$classes" .
printf 'Standalone QA observer at %s/build/inventoryqa.jar\n' "$PWD"
