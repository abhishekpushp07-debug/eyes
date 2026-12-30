#!/usr/bin/env bash
# One evening: new episodes from the writer's folder to the screen, in one run.
#   tools/book3/episodes-in.sh <title> <10-12|s2.1-3> [--from <folder of chapters>] [--before <compiled title>] [--runs <seasons>] [--no-glass]
# One question after the other. It stops at the first one that a person has to answer, and says who. The page is build/reports/evening/<title>.md
# and holds no word of the story. Exit 0: everything was asked and answered. 1: somebody has to decide. 3: nothing is wrong, but something was not asked.
set -uo pipefail
here=$PWD; cd "$(git rev-parse --show-toplevel)" || exit 2
usage() { sed -n '3p' "$0" | cut -c5-; exit 2; }
path() { case $1 in /*) echo "$1" ;; *) echo "$here/$1" ;; esac; }
title=; span=; from=; before=; runs=10000; glass=yes
while [ $# -gt 0 ]; do
  case $1 in
    --from) [ $# -gt 1 ] || usage; from=$(path "$2"); shift ;;
    --before) [ $# -gt 1 ] || usage; before=$(path "$2"); shift ;;
    --runs) [ $# -gt 1 ] || usage; runs=$2; shift ;;
    --no-glass) glass= ;;
    -*) usage ;;
    *) if [ -z "$title" ]; then title=$1; elif [ -z "$span" ]; then span=$1; else usage; fi ;;
  esac
  shift
done
[[ $title =~ ^[a-z][a-z0-9_-]*$ && $span =~ ^([A-Za-z0-9_-]+\.)?([0-9]+)-([0-9]+)$ && $runs =~ ^[1-9][0-9]*$ ]] || usage
numbers=${span##*.}; first=${numbers%-*}; last=${numbers#*-}
[ "$first" -le "$last" ] || usage

studioc=${STUDIOC:-}; walk=${WALK:-tools/book3/walk.sh}
if [ -z "$studioc" ]; then
  bash tools/book3/p.sh :script:cli:installDist > /dev/null || { echo "studioc does not build, so nothing was asked"; exit 2; }
  studioc=script/cli/build/install/studioc/bin/studioc
fi
out=build/reports/evening; mkdir -p "$out/logs"; page=$out/$title.md; rows=(); left=0; n=0; now=build/titles/$title
# What is out now may be the last compiled title itself, and that is written anew in a moment.
if [ -n "$before" ]; then rm -rf "$out/before"; cp -r "$before" "$out/before" || { echo "no compiled title: $before"; exit 2; }; fi

finish() { # what stands at the end, exit code
  { echo "# $title, episodes $first to $last"; echo; echo "$1"; echo; echo "| Question | Answer | Who can act |"; echo "|---|---|---|"; printf '%s\n' "${rows[@]}"; } > "$page"
  echo "$1"; echo "page: $page"; exit "$2"
}
ask() { # the question, who answers when it is no, the command
  local question=$1 who=$2 log; shift 2; n=$((n + 1)); log=$out/logs/$n.txt
  if "$@" > "$log" 2>&1; then rows+=("| $question | yes | |"); echo "yes   $question"; return; fi
  rows+=("| $question | **no**, see \`$log\` | $who |"); echo "NO    $question"; grep -v "^Picked up " "$log" | tail -n 12 | sed 's/^/      /'
  finish "It stops here: $question The next step is for $who." 1
}
skip() { rows+=("| $1 | not asked: $2 | |"); echo "-     $1 Not asked: $2"; left=$((left + 1)); }
same() { # nothing that was out already begins again or asks the writer
  "$studioc" diff "$out/before" "$now" | tee /dev/stderr | { ! grep -q "Writer must decide\|Unable to verify"; }
}
glass() { for ((episode = first; episode <= last; episode++)); do bash "$walk" "$title" "$episode" || return 1; done; }

if [ -n "$from" ]; then ask "Are the chapters in the title as they were written?" "the writer" "$studioc" story intake "$from" --into "$title"
else skip "Are the chapters in the title as they were written?" "no folder was named with --from"; fi
ask "Does the title compile?" "whoever binds the episodes" "$studioc" compile "$title"
ask "Is everything the episodes ask for bound, or plain text with a reason?" "the writer" "$studioc" needs "$title" --episodes "$span"
ask "Do films, walls and rooms fit, and can the weakest phone answer?" "whoever makes the pictures" "$studioc" media "$title"
if [ -n "$before" ]; then ask "Do the saves of the version before go on?" "the writer" same
else skip "Do the saves of the version before go on?" "no compiled title was named with --before"; fi
ask "Do $runs seasons reach the end of episode $last, and none is stuck?" "whoever binds the episodes" "$studioc" sim "$title" --through "$last" --runs "$runs"
if [ -n "$glass" ]; then ask "Does the real screen end where the engine ends, on every road?" "whoever builds the tool at which it stopped" glass
else skip "Does the real screen end where the engine ends, on every road?" "it was called with --no-glass"; fi
if [ $left = 0 ]; then finish "Every question was asked, and every answer is yes. The writer can play it tonight." 0
else finish "Nothing is wrong so far, but $left of the questions were not asked." 3; fi
