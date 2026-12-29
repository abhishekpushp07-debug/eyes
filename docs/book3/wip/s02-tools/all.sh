#!/usr/bin/env bash
# all.sh <modules>: compile them and run every test class, outside Gradle
cd "$(git rev-parse --show-toplevel)" || exit 1
L=/tmp/claude-0/s/235108069651/scratchpad/lead
bash $L/kc.sh "$@" || exit 1
for m in "$@"; do
  c=$(cd $m/src/test/kotlin 2>/dev/null && grep -rlE "@Test" . | sed 's#^\./##; s#/#.#g; s#\.kt$##' | sort)
  [ -z "$c" ] && continue
  echo "== $m"; log=$L/ju-$(basename "$PWD")-${m//\//-}.log
  bash $L/ju.sh $m $c > $log 2>&1
  grep -E "^[0-9]+\) |^Tests run|^OK" $log | cut -c1-200
done
