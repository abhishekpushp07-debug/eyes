#!/usr/bin/env bash
# Compiles :kernel, :script:model and :engine for Kotlin/JS. A Java type that standin/ does not know fails it.
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
mkdir -p build/book3-logs; log=$root/build/book3-logs/second-$(date +%H%M%S)-$$.log
exec 9>/tmp/book3-gradle.lock; flock 9
./gradlew -p tools/book3/second --console=plain --max-workers=3 compileKotlinJs "$@" >"$log" 2>&1 9>&-; code=$?
[ $code = 0 ] || grep -E '^e: |went wrong|^> |^  +[A-Z]' "$log" | sed "s#file://$root/##" | cut -c1-240 | head -60
echo "exit $code · log $log"; exit $code
