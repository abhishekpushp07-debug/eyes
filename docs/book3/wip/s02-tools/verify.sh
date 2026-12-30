#!/usr/bin/env bash
# verify.sh <commit> <tasks...>: full checks of one commit in their own checkout
cd /home/user/w/v && git checkout -q --detach "$1" && shift && { [ -z "$PROBE" ] || cp "$PROBE" sim/src/test/kotlin/studio/sim/; } && bash tools/book3/g.sh --continue "$@"
