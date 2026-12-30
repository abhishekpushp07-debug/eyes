#!/usr/bin/env bash
# One lint at a time for the crew: two at once and a build ran the computer out of memory (08:22).
exec flock /tmp/s08-lint.lock bash tools/book3/lint.sh "$@"
