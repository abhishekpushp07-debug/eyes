#!/usr/bin/env bash
# Breaks the kept board of cross-examination (kill-1 of AUDIT-6), one break at a time, and takes each back.
# Run on 30 December: 4 of 4 red. A tree with changes is refused, for a stopped run would leave a broken line in it.
cd "$(git rev-parse --show-toplevel)" || exit 1
S=surfaces/src/main/kotlin/studio/surfaces/cross
[ -z "$(git status --short $S)" ] || { echo "$S has changes"; exit 1; }
b() {
  python3 - "$S/$1" "$2" "$3" <<'P' || exit 1
import sys
p, a, c = sys.argv[1:]
s = open(p).read()
assert s.count(a) == 1, (s.count(a), a)
open(p, 'w').write(s.replace(a, c))
P
  echo "== $2 -> $3"
  tools/book3/g.sh -I docs/book3/wip/s14-heap.init.gradle.kts :surfaces:testDebugUnitTest --tests '*CrossKeptTest' --tests '*CrossRetryTest' | tail -1
  git checkout -q -- "$S/$1"
}
b CrossScene.kt 'return now ?: last.value' 'return now'
b CrossRetry.kt 'live?.laid(evidence) ?: wrong ?:' 'wrong ?: live?.laid(evidence) ?:'
b EvidenceRows.kt 'source.row ?: counts' 'counts'
b CrossRetry.kt 'if (left.firstOrNull() != attempt.index.toString()) return null' 'if (left.isEmpty()) return null'
