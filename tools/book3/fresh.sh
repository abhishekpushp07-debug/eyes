#!/usr/bin/env bash
# Decision 39: does a crew that has just cloned the join get a build? One small test through p.sh and one through g.sh, in a checkout made for it.
#   tools/book3/fresh.sh [commit]      default: origin/book3/joined
set -uo pipefail
cd "$(git rev-parse --show-toplevel)" || exit 1
at=$(git rev-parse "${1:-origin/book3/joined}") || exit 1
room=$(mktemp -d); trap 'git worktree remove --force "$room/eyes" 2>/dev/null; rm -rf "$room"' EXIT
git worktree add -q --detach "$room/eyes" "$at" || exit 1
cd "$room/eyes" || exit 1
export BOOK3_LOCK=${BOOK3_LOCK:-/tmp/book3-join.lock}  # a third build at once was killed for lack of memory
bash tools/book3/p.sh :kernel:test --tests '*VocabTest' --tests '*RngTest' 2>&1 | tail -1; one=${PIPESTATUS[0]}
STUDIO_PURE=1 bash tools/book3/g.sh :engine:test --tests '*EngineApiTest' 2>&1 | tail -1; two=${PIPESTATUS[0]}
echo "fresh ${at:0:9}: p.sh $one, g.sh $two"; exit $((one | two))
