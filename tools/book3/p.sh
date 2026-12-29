#!/usr/bin/env bash
# Like g.sh, for the modules without Android only: works while dl.google.com is closed, and is quicker where it is open.
#   tools/book3/p.sh :engine:test --tests 'studio.engine.WorldTest'      also: detekt ktlintCheck checkPurity checkGenericity simTitles
STUDIO_PURE=1 exec bash "$(dirname "$0")/g.sh" "$@"
