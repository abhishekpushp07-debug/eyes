#!/bin/bash
# ktlint and detekt over ALL modules (4 GB of its own), in the queue of the crew.   detekt.sh folder
cd "$1" || exit 1; unset STUDIO_PURE
WORKERS=2 tools/book3/g.sh --continue ktlintCheck detekt checkGenericity checkPurity mountCheck | tail -3 | cut -c1-240
L=$(ls -t build/book3-logs/*.log | head -1); grep -aE "\.kt:[0-9]+" $L | grep -v "^w:" | sed 's/\x1b\[[0-9;]*m//g' | cut -c1-240 | sort -u | head -40
echo "detekt over"
