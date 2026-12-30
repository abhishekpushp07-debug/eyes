#!/usr/bin/env bash
# ktlint over every Kotlin file, 2 minutes:  ktlint.sh        in the tree; tools/book3/lint.sh <file> lays a file out by itself
cd "$(git rev-parse --show-toplevel)" || exit 1; export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
K=$(find ~/.gradle/caches/modules-2 -name 'ktlint-cli-*-all.jar' | head -1)
java -Xmx2g -cp "$K" com.pinterest.ktlint.Main --editorconfig=.editorconfig $(git ls-files '*.kt' | grep -vE '^(tools|build-logic)/') 2>&1 | grep -E '\.kt:[0-9]+' | sed "s#$PWD/##"
