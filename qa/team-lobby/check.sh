#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${JAVA_HOME:?JDK 17 required}"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
"$JAVA_HOME/bin/javac" --release 17 -encoding UTF-8 -d "$work" src/main/java/dev/shootermode/survival/PrepLobbyAgreement.java qa/team-lobby/AgreementChecks.java
"$JAVA_HOME/bin/java" -cp "$work" dev.shootermode.survival.AgreementChecks
jar="$(find build/libs -maxdepth 1 -name 'shootermode-*.jar' -print -quit)"
[[ -f "$jar" && -f ${1:-build/cache}/compile.cp ]]
cp="$(cat ${1:-build/cache}/compile.cp):$jar"
"$JAVA_HOME/bin/javac" --release 17 -encoding UTF-8 -cp "$cp" -d "$work" qa/team-lobby/{LifecycleChecks,DepartureChecks}.java
"$JAVA_HOME/bin/java" -cp "$work:$cp" dev.shootermode.survival.LifecycleChecks
"$JAVA_HOME/bin/java" -cp "$work:$cp" dev.shootermode.survival.DepartureChecks
"$JAVA_HOME/bin/javac" --release 17 -proc:none -encoding UTF-8 -cp "$jar" -d "$work" qa/team-lobby/{WaitingChecks,TeamWatchChecks}.java
for suite in WaitingChecks TeamWatchChecks; do
    "$JAVA_HOME/bin/java" -cp "$work:$jar" "dev.shootermode.survival.$suite"
done
