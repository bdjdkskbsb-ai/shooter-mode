#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${JAVA_HOME:?JDK 17 required}"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
"$JAVA_HOME/bin/javac" --release 17 -encoding UTF-8 -d "$work" src/main/java/dev/shootermode/survival/PrepLobbyAgreement.java qa/team-lobby/AgreementChecks.java
"$JAVA_HOME/bin/java" -cp "$work" dev.shootermode.survival.AgreementChecks
"$JAVA_HOME/bin/javac" --release 17 -encoding UTF-8 -d "$work" src/main/java/dev/shootermode/survival/PrepWaitingState.java qa/team-lobby/WaitingChecks.java
"$JAVA_HOME/bin/java" -cp "$work" dev.shootermode.survival.WaitingChecks
jar="$(find build/libs -maxdepth 1 -name 'shootermode-*.jar' -print -quit)"
[[ -f "$jar" && -f build/cache/compile.cp ]]
cp="$(cat build/cache/compile.cp):$jar"
"$JAVA_HOME/bin/javac" --release 17 -encoding UTF-8 -cp "$cp" -d "$work" qa/team-lobby/LifecycleChecks.java
"$JAVA_HOME/bin/java" -cp "$work:$cp" dev.shootermode.survival.LifecycleChecks
