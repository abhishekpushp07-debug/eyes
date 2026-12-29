#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the directory of existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
zoom=${3:?Pass the technical reference ui/phone ZoomGeometry.kt}
echo "bc741f74a773d114a6079a8db5ca1a078678e4933173e84468f734baecbc409d  $zoom" | sha256sum -c -
src=$root/apps/evidence/src
media=$root/../P48.03/media/video/src/main/kotlin/studio/media/video
viewer=$root/../P48.11/apps/evidence/src/main/kotlin/studio/apps/evidence/clip
clock=$root/../P48.05/media/video/src/main/kotlin/studio/media/video/host/FrameClock.kt
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2 -Xmx270m -XX:+UseSerialGC
     -XX:TieredStopAtLevel=1)
printf '%s\n' 'package android.view' 'class Surface' > "$out/Surface.kt"
printf '%s\n' 'package studio.kernel' '@JvmInline value class AssetId(val value: String)' > "$out/AssetId.kt"
cat > "$out/State.kt" <<'KT'
package androidx.compose.runtime
import kotlin.reflect.KProperty
annotation class Stable
class Cell<T>(var value: T)
fun mutableFloatStateOf(value: Float) = Cell(value)
fun <T> mutableStateOf(value: T) = Cell(value)
operator fun <T> Cell<T>.getValue(owner: Any?, key: KProperty<*>) = value
operator fun <T> Cell<T>.setValue(owner: Any?, key: KProperty<*>, newValue: T) { value = newValue }
KT
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" "$out"/{Surface,AssetId,State}.kt "$media"/{api,fake}/*.kt \
    "$viewer"/*.kt "$zoom" "$clock" "$src"/main/kotlin/studio/apps/evidence/clip/*.kt \
    "$src"/test/kotlin/studio/apps/evidence/{FilmStrip,ClipZoom}Test.kt
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore \
    studio.apps.evidence.FilmStripTest studio.apps.evidence.ClipZoomTest
