#!/usr/bin/env bash
# Builds and tests the modules without Android on a computer that cannot reach dl.google.com.
#   tools/book3/pure.sh :engine:test --tests 'studio.engine.HandOverTest'      the arguments of Gradle; also detekt, ktlintCheck
# It mirrors the working copy into build/pure with the real module scripts and rules, minus every Android part. One build at a time.
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
command -v rsync >/dev/null && ls -d /usr/lib/jvm/*17* >/dev/null 2>&1 ||
  (apt-get update -qq; DEBIAN_FRONTEND=noninteractive apt-get install -y -qq rsync openjdk-17-jdk-headless) >/tmp/pure-apt.log 2>&1
mkdir -p ~/.gradle/init.d build/pure build/book3-logs && cp tools/book3/central-mirror.init.gradle.kts ~/.gradle/init.d/
pure=build/pure; log=build/book3-logs/$(date +%H%M%S)-$$.log
exec 9>/tmp/book3-gradle.lock; flock 9
rsync -a --delete --exclude build --exclude .gradle --exclude .kotlin --exclude __pycache__ \
  --exclude /settings.gradle.kts --exclude /build.gradle.kts --exclude /gradle.properties --exclude /build-logic \
  --include /titles --include /docs --include /kernel --include /script --include /engine --include /sim --include /testkit \
  --include /config --include /tools --include /gradle --include /gradlew --exclude '/*' ./ $pure/
# The purity, genericity and mount checks read these sources; nothing here compiles them.
rsync -a --delete --exclude 'build/' --exclude 'convention/src/test/' --exclude .gradle --exclude .kotlin \
  --exclude 'StudioAndroid*' --exclude 'CheckNativeLibs*' --exclude 'CheckReleaseContents*' --exclude 'SizeReport*' --exclude 'SizeBudget.kt' --exclude 'StudioShots.kt' \
  --exclude 'StudioSettingsPlugin.kt' --exclude 'StudioGatePlugin.kt' --exclude 'StudioQualityPlugin.kt' --exclude 'convention/build.gradle.kts' \
  build-logic $pure/
put() { cmp -s - "$1" <<<"$2" || printf '%s\n' "$2" >"$1"; }      # an unchanged file keeps its time, so Gradle stays warm
q=build-logic/convention/src/main/kotlin/StudioQualityPlugin.kt
put $pure/$q "$(sed -e '/AndroidComponentsExtension;*$/d' -e '/AndroidComponentsExtension::class/d' $q)"
put $pure/build-logic/convention/build.gradle.kts "$(sed -E '/libs\.(agp|bundletool|compose\.compiler)/d; /register\("(android|settings)/,/^        }/d' build-logic/convention/build.gradle.kts)"
put $pure/settings.gradle.kts "$(sed -E '/studio\.settings/d; /"(:platform|:media|:render|:ui|:apps|:surfaces|:app|:benchmark|:desk|:panel)[:a-z0-9]*",/d; /google\(\)/d' settings.gradle.kts)"
put $pure/build.gradle.kts 'plugins {
    id("studio.titlepack")
    id("studio.sim")
}
apply<StudioApiPlugin>()
tasks.register("checkModuleGraph") // needs the Android modules; the real one runs in the join'
put $pure/gradle.properties "$(sed 's/-Xmx4g/-Xmx3g/' gradle.properties)"
cd $pure || exit 1
./gradlew --console=plain --max-workers=4 "$@" >"$root/$log" 2>&1 9>&-; code=$?
[ $code = 0 ] || grep -nE -A25 -m1 '^e: |FAILED$|^\* What went wrong' "$root/$log" | cut -c1-260 | head -40
python3 -I - "$root/$log" <<'P'
import glob, os, re, sys, time
import xml.etree.ElementTree as E
ran = set(re.findall(r"^> Task (\S+):(\w*[tT]est\w*)$", open(sys.argv[1]).read(), re.M))
n = [0, 0, 0]
for m, t in ran:
    for f in glob.glob(f"{m.strip(':').replace(':', '/')}/build/test-results/{t}/*.xml"):
        r = E.parse(f).getroot(); n = [a + int(r.get(k)) for a, k in zip(n, ("tests", "failures", "skipped"))]
print("ran %d tests, %d failed, %d skipped" % tuple(n))
P
echo "exit $code · log $log"; exit $code
