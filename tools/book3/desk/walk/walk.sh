#!/usr/bin/env bash
# The real app as a phone in the terminal, for somebody who plays a title or a fixture without having built it. Use it in a worktree of its own: it
# lays its driver among the tests of the app, and that may never be committed.
#   walk.sh build            compile the app with every title and fixture in it (waits for the build slot, once)
#   walk.sh start            open the app; prints the first screen
#   walk.sh do "tap 180 400" one order or several, separated by ';'; prints what the screen says and the name of the picture
#   walk.sh stop
# Orders (places in dp): tap x y · hold x y · drag x1 y1 x2 y2 [ms] · pinch x1 y1 x2 y2 x3 y3 x4 y4 · wait ms · back · look · do N · do N extra (a slider: do N place)
set -u
here=$(cd "$(dirname "$0")" && pwd); cd "$(git rev-parse --show-toplevel)" || exit 1
desk=$PWD/build/walk
answer() { # waits for the answer after number $1
  local next; next=$(printf %03d $(($1 + 1)))
  for _ in $(seq 1 1200); do
    [ -f "$desk/$next.txt" ] && { cat "$desk/$next.txt"; echo "picture: $desk/$next.png"; return; }
    kill -0 "$(cat "$desk/pid")" 2>/dev/null || { echo "the app has ended:"; tail -30 "$desk/log" | cut -c1-240; return 1; }
    sleep 0.1
  done
  echo "no answer after two minutes"; return 1
}
last() { ls "$desk" | grep -E '^[0-9]+\.txt$' | sort | tail -1 | sed 's/^0*//;s/\.txt//'; }
case ${1:-help} in
  build)
    cp "$here/WalkTest.kt" app/src/test/kotlin/studio/app/WalkTest.kt
    bash tools/book3/g.sh --no-configuration-cache -I "$here/line.init.gradle.kts" :app:testDebugUnitTest --tests studio.app.ManifestTest :app:walkLine ;;
  start)
    [ -d "$desk" ] && mv "$desk" "$desk-$(date +%H%M%S)" # an earlier walk may be somebody's report
    mkdir -p "$desk"
    ( cd app && exec java -Xmx1500m "-Dwalk.dir=$desk" "@../build/walk.args" org.junit.runner.JUnitCore studio.app.WalkTest >"$desk/log" 2>&1 ) &
    echo $! > "$desk/pid"; disown; answer 0 ;;
  do) n=$(last); echo "$2" | tr ';' '\n' > "$desk/order"; mv "$desk/order" "$desk/in"; answer "$n" ;;
  stop) echo stop > "$desk/in"; sleep 3; tail -3 "$desk/log" ;;
  *) sed -n 2,9p "$0" ;;
esac
