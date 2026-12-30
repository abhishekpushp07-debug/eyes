#!/usr/bin/env bash
# all.sh <modules>: compile them and run every test class, outside Gradle
cd "$(git rev-parse --show-toplevel)" || exit 1
T=docs/book3/wip/s02-tools; L=${BOOK3_KC:-/home/user/w}/kc; mkdir -p $L
bash $T/kc.sh "$@" || exit 1
for m in "$@"; do
  c=$(cd $m/src/test/kotlin 2>/dev/null && grep -rlE "@Test" . | sed 's#^\./##; s#/#.#g; s#\.kt$##' | sort)
  [ -z "$c" ] && continue
  echo "== $m"; log=$L/ju-$(basename "$PWD")-${m//\//-}.log
  bash $T/ju.sh $m $c > $log 2>&1
  grep -E "^[0-9]+\) |^Tests run|^OK" $log | cut -c1-200
done
