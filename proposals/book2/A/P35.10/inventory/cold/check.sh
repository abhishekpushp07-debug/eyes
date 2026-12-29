#!/usr/bin/env bash
# Use inventory/README.md through its base.jar and regression steps with these full revisions.
# Technical 5318a2bce38e7d2a08aaed51390d89613e977155, A 16a60e516cd6223ebc9ddc7f1ce44e381f74a901
# G ccfbbefdbe17251554f50358e50ffae6d973c987, H 3a3cd060ef3cd5815c14af797583fc58621fceab
# J 4e7a5e577f33ca9906ba3ff4fa6c92e2d37e20d9. Set BASE, LIB and RUN as there. Then bash check.sh.
# The two original bridge tests stay on J48. This run includes the inventory unit cases on J50.
# Bind J50 before construction. Supply the resulting writer and all expected versioned installed files.
# Check current before each return, use and render. Withdraw before changing selection, files or authority.
# The delivery owner supplies fresh atomic scans, verified bytes and independent settled generations.
# No durable recovery, compiler, ledger, production module wiring or formal acceptance is claimed.
set -euo pipefail
date -u +start=%FT%TZ
trap 'rc=$?; echo exit=$rc; date -u +end=%FT%TZ' EXIT
cd "$(dirname "$0")"
inv="$BASE/proposals/book2/A/P35.10/inventory"
j="$BASE/proposals/book2/J/P43.16/app/src/main/kotlin/studio/app/delivery/DeliveryCoordinator.kt"
sha256sum check.sh *.kt "$j"
out=$(mktemp -d "$RUN/cold.XXXXXXXX")
# Compile the original receipt implementation without unrelated network and platform types.
{
  echo 'package studio.app.delivery'
  echo 'import java.io.IOException'
  echo 'import studio.services.core.delivery.UnitId'
  sed -n '/^internal class Discard(/,/^internal class InstallationReceipts</p' "$j"
  sed -n '/^internal class InstallationReceipts</,/^}/p' "$j" | tail -n +2
} > "$out/Receipts.kt"
sha256sum "$out/Receipts.kt"
cp="$RUN/base.jar:$LIB/kotlin-stdlib-2.5.0.jar:$LIB/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx320m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
     "-Djava.io.tmpdir=$out")
"${jvm[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
  -Xfriend-paths="$RUN/base.jar" -cp "$cp" -d "$out/check.jar" "$inv/src" "$out/Receipts.kt" ./*.kt
for suite in studio.app.delivery.NotebookReopenTest studio.apps.ledger.NotebookInventoryTest; do
  echo "$suite"
  "${jvm[@]}" -cp "$out/check.jar:$cp" org.junit.runner.JUnitCore "$suite"
done
