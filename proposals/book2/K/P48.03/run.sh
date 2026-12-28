#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the folder with the pinned Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
src=$root/media/video/src
main=$src/main/kotlin/studio/media/video
test=$src/test/kotlin/studio/media/video/FakeVideoEngineTest.kt
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -Xmx256m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
# Disposable signature doubles only, outside the Android module.
cat > "$out/Surface.kt" <<'KT'
package android.view
class Surface
KT
cat > "$out/AssetId.kt" <<'KT'
package studio.kernel
@JvmInline value class AssetId(val value: String)
KT
cat > "$out/SurfaceProbe.kt" <<'KT'
import android.view.Surface
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine
import kotlin.test.Test

class SurfaceProbe {
    @Test
    fun detachFreezesTheFrameAndReleasesTheBorrowedReference() {
        var now = 0L
        val engine = FakeVideoEngine { now }
        val p = engine.open(ClipRef(AssetId("sample"), true, false, 120, 24))
        val surface = Surface()
        p.attach(surface)
        check(engine.attached)
        p.play()
        now = 1000
        p.detach()
        now = 2000
        check(!engine.attached && p.frame() == 24 && p.state.value == PlaybackState.Paused(24))
        p.attach(surface)
        check(engine.attached)
        p.close()
        p.attach(surface)
        check(!engine.attached)
    }
}
KT
"${jvm[@]}" -version
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" "$main"/{api,fake}/*.kt "$test" "$out"/*.kt
api=("$out"/classes/studio/media/video/api/*.class)
"${jvm[@]}" -m jdk.jdeps/com.sun.tools.javap.Main -public "${api[@]}" > "$out/api.txt"
grep -q 'interface studio.media.video.api.ClipPlayback' "$out/api.txt"
grep -q 'interface studio.media.video.api.VideoEngine' "$out/api.txt"
if grep -Ei 'androidx[./]media3|com[./]google[./]android[./]exoplayer' "$out/api.txt"; then
    exit 1
fi
echo "Public API dump checked for player references in ${#api[@]} class files"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.media.video.FakeVideoEngineTest SurfaceProbe
