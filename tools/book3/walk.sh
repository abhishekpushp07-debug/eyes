#!/usr/bin/env bash
# Plays a title on the real screens and compares it with the engine after every answer. Read docs/book3/walk.md.
#   tools/book3/walk.sh <title> [episode] [--roads best|wrong|cover|seed=7,seed=8|journal=<file>] [--film]
# Exit 0 only when every road ended where the engine ends and nothing was found on the way.
here=$PWD; root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
usage() { sed -n '3,4p' "$0" | cut -c3-; exit 2; }
title=; episode=; roads=; film=
while [ $# -gt 0 ]; do
  case $1 in
    --roads) roads=${2:?$(usage)}; shift
      case $roads in journal=[!/]*) roads=journal=$here/${roads#journal=} ;; esac ;;
    --film) film=all ;;
    -*) usage ;;
    *[!0-9]*) title=$1 ;;
    *) episode=$1 ;;
  esac
  shift
done
[ -n "$title" ] || usage
mkdir -p build
# One evening: everything it has. A season: the best road, because every other evening of a cover would begin somewhere else.
roads=${roads:-$([ -n "$episode" ] && echo cover || echo best)}
results=app/build/test-results/testDebugUnitTest
rm -rf app/build/walk; rm -f "$results"/*OrderedWalkTest*.xml
export STUDIO_WALK=$film STUDIO_WALK_TITLE=$title STUDIO_WALK_EPISODE=$episode STUDIO_WALK_ROADS=$roads
bash tools/book3/g.sh compileTitles simTitles "-Pstudio.titles=$title" > build/walk-robot.txt 2>&1; robot=$?
bash tools/book3/g.sh :app:testDebugUnitTest --rerun --tests '*OrderedWalkTest*' > build/walk-glass.txt 2>&1
python3 -I tools/book3/walk_report.py "$title" "$roads" "$robot" "$results" "$film"
