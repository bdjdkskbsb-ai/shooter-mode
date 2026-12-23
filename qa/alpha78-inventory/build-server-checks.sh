#!/bin/bash
# Build only a disposable fixture from sources. No game files or worlds are touched.
set -euo pipefail
cd "$(dirname "$0")/../.."
mkdir -p build
fixture=$(mktemp -d "$PWD/build/inventory-fixture.XXXXXX")
cp -R src tools build.py "$fixture"
cp qa/alpha78-inventory/ServerChecks.java "$fixture/src/main/java/dev/shootermode/survival/pack/"
python3 -B "$fixture/build.py" --offline --cache "$PWD/build/cache"
printf 'QA ONLY. Never publish %s/build/libs/\n' "$fixture"
