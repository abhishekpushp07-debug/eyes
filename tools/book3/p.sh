#!/usr/bin/env bash
# Like g.sh, for the modules without Android only. One of these fits beside one real build, a second one waits. Never both in the same folder:
# they would delete each other's classes.
#   tools/book3/p.sh :engine:test --tests 'studio.engine.WorldTest'      also: detekt ktlintCheck checkPurity checkGenericity simTitles
STUDIO_PURE=1 BOOK3_LOCK=/tmp/book3-pure-0.lock exec bash "$(dirname "$0")/g.sh" "$@"
