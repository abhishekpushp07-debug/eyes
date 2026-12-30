#!/bin/bash
# breaks.sh <script.py> <gradle args>: keeps every file it will touch, breaks, runs, and always puts them back
cd /home/user/w/c; script=$1; shift; keep=build/look/kept; rm -rf $keep; mkdir -p $keep
files=$(python3 "$script" list)
for f in $files; do mkdir -p $keep/$(dirname $f); cp -p $f $keep/$f; done
back() { for f in $files; do cp $keep/$f $f; done; for f in $files; do cmp $f $keep/$f && echo "back $f"; done; }
trap back EXIT
python3 "$script" break || exit 1
NOLINT=1 bash build/look/gap.sh "$@"
