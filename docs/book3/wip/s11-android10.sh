#!/bin/bash
# The Android round in pieces, so that a worker's build can go in between.   android10.sh folder task-list...  (one argument = one build)
cd "$1" || exit 1; shift; unset STUDIO_PURE; export WORKERS=2
tools/book3/robolectric.sh | tail -1
for part in "$@"; do
  echo "## $part"
  eval "tools/book3/g.sh --continue $part" 2>&1 | tail -1 | cut -c1-200
  L=$(ls -t build/book3-logs/*.log | head -1); grep -aE "^e: |Test > .* FAILED|^[A-Za-z0-9]+ > .* FAILED|> Task .*FAILED|^BUILD|disappeared" "$L" | sort -u | head -30 | cut -c1-240
done
echo "android over"
