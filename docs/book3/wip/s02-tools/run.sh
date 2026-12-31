#!/usr/bin/env bash
# run.sh <tree> <gradle test task> "<breaks>" <test classes...>: each break once, one line for each: the break, and the tests that noticed it
cd "$1" || exit 1; task=$2; breaks=$3; shift 3; args=(); for t in "$@"; do args+=(--tests "*$t"); done
for b in none $breaks; do
  BRK=$b bash tools/book3/g.sh "$task" "${args[@]}" --rerun > /tmp/brk-$$.txt 2>&1
  last=$(tail -1 /tmp/brk-$$.txt); log=$(echo "$last" | sed 's/.*log //')
  red=$(grep -oE '^[A-Za-z]+Test > .* FAILED' "$log" | sed 's/ > /./; s/ FAILED//' | sort -u | paste -sd'|')
  echo "$b · $(echo "$last" | cut -d· -f1,2) · ${red:-NOBODY}"
done
