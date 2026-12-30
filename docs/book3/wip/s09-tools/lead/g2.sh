#!/usr/bin/env bash
# g.sh in one of two slots, so that two builds of this crew run beside each other. Not committed.
for s in 0 1; do flock -n /tmp/book3-pure-$s.lock true && break; done
BOOK3_LOCK=/tmp/book3-pure-$s.lock exec bash tools/book3/g.sh "$@"
