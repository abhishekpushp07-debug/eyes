#!/usr/bin/env bash
# Makes this cloud computer ready to build. Safe to run again. The last line is the answer: READY, or BLOCKED and which site.
cd "$(git rev-parse --show-toplevel)" || exit 1
mkdir -p ~/.gradle/init.d build && cp tools/book3/central-mirror.init.gradle.kts ~/.gradle/init.d/
bash tools/book3/robolectric.sh # else the first Android test dies after ten minutes with 429
bash tools/book3/machine.sh 2>&1 | tail -3
