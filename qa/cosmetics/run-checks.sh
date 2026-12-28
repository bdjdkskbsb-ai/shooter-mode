#!/bin/sh
# Standalone checks for the resource/ID contract. No Minecraft runtime required.
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
TMP=$(mktemp -d)
trap 'rm -rf -- "$TMP"' EXIT HUP INT TERM
mkdir "$TMP/classes"
PRESET="$ROOT/src/main/java/dev/shootermode/cosmetic/AppearancePreset.java"
CHECKS="$ROOT/qa/cosmetics/AppearancePresetChecks.java"
if command -v javac >/dev/null 2>&1; then
    javac --release 17 -d "$TMP/classes" "$PRESET" "$CHECKS"
else
    # An OpenJDK runtime with jdk.compiler may expose the compiler only through Java's API.
    cat > "$TMP/Compile.java" <<'JAVA'
import javax.tools.ToolProvider;
class Compile {
    public static void main(String[] args) {
        var compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IllegalStateException("JDK compiler required");
        int code = compiler.run(null, null, null, "--release", "17", "-d", args[0], args[1], args[2]);
        if (code != 0) throw new IllegalStateException("Compilation failed: " + code);
    }
}
JAVA
    java "$TMP/Compile.java" "$TMP/classes" "$PRESET" "$CHECKS"
fi
java -Djava.awt.headless=true -cp "$TMP/classes" AppearancePresetChecks "$ROOT/src/main/resources"
