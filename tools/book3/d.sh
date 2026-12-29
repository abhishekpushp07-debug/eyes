#!/usr/bin/env bash
# Like p.sh, for the Compose modules while Android is closed: their real sources against Compose for the desktop, from Maven Central only.
#   tools/book3/d.sh :ui:phone:compileKotlin                                  also :ui:kit :surfaces :apps:files :apps:ledger :render:fx
#   tools/book3/d.sh :surfaces:test --tests 'studio.surfaces.compare.*'       every test that needs no activity, view or shadow of Robolectric
# Shot tests run as they stand (Shot.capture, Shot.matrix with its checks of 48 dp and of cut text). They draw to build/desk/shots/<module>/,
# all of one name side by side in sheets/<name>.png, two pixels a dp (-Pdensity=1 for the size of a golden). They compare with nothing.
# A result here is written "desk" and never counts as the Android build. Known to differ: Compose is 1.9 instead of ours, so newer calls
# live in desk/stub; half-bold is a little heavier, serif 4 percent narrower; Back, the keyboard and the shaders of :render:fx do nothing.
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
mkdir -p build/book3-logs; log=$root/build/book3-logs/$(date +%H%M%S)-$$.log
exec 9>/tmp/book3-gradle.lock; flock 9
STUDIO_PURE=1 ./gradlew -p tools/book3/desk --console=plain --max-workers=3 "$@" >"$log" 2>&1 9>&-; code=$?
[ $code = 0 ] || grep -nE -A25 -m1 '^e: |FAILED$|^\* What went wrong' "$log" | cut -c1-260 | head -40
echo "exit $code · log $log"; exit $code
