#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
"${JAVA_HOME:?Set JAVA_HOME to JDK 17}/bin/javac" --release 17 -d "$classes" src/main/java/dev/shootermode/survival/IssueTransaction.java qa/ordinary-stock-issue/IssueTransactionChecks.java
"$JAVA_HOME/bin/java" -cp "$classes" dev.shootermode.survival.IssueTransactionChecks
