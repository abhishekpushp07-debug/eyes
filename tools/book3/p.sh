#!/usr/bin/env bash
# The older name of g.sh for the modules without Android (decision 10). One build, one daemon, one lock.
STUDIO_PURE=1 exec bash "$(dirname "$0")/g.sh" "$@"
