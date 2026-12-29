#!/usr/bin/env bash
# Like g.sh, for the modules without Android only: works while dl.google.com is closed. Two of these fit beside each other, a third waits.
#   tools/book3/p.sh :engine:test --tests 'studio.engine.WorldTest'      also: detekt ktlintCheck checkPurity checkGenericity simTitles
for slot in 0 1; do flock -n "/tmp/book3-pure-$slot.lock" true && break; done
STUDIO_PURE=1 BOOK3_LOCK="/tmp/book3-pure-$slot.lock" exec bash "$(dirname "$0")/g.sh" "$@"
