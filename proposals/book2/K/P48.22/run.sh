#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin, coroutines and JUnit jar directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
model=$(cd "${3:?Pass the model output directory from P48.13}" && pwd)
ref=$(cd "${4:?Pass the pinned technical reference root}" && pwd)
zoom=$ref/ui/phone/src/main/kotlin/studio/ui/phone/media/ZoomGeometry.kt
echo "bc741f74a773d114a6079a8db5ca1a078678e4933173e84468f734baecbc409d  $zoom" | sha256sum -c -
k=$root/..
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compiler=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
          -Werror -no-stdlib -no-reflect -jvm-target 17)
printf '%s\n' 'package android.view' 'class Surface' > "$out/Surface.kt"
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
"${compiler[@]}" -classpath "$model:$cp" -d "$out/support" "$out"/{Surface,State}.kt "$zoom" \
    "$k/P48.03/media/video/src/main"
"${compiler[@]}" -classpath "$out/support:$model:$cp" -d "$out/classes" \
    "$k"/P48.{11,12,15}/apps/evidence/src/main "$root/apps/evidence/src/main"
"${compiler[@]}" -classpath "$out/classes:$out/support:$model:$cp" -Xfriend-paths="$out/classes" -d "$out/tests" \
    "$root/apps/evidence/src/test" "$root/verification" "$k/P48.21/app/src/main"
"${jvm[@]}" -cp "$out/tests:$out/classes:$out/support:$model:$cp" org.junit.runner.JUnitCore \
    studio.apps.evidence.{DescribedClipTest,ClipTwinsTest,FilmActionsTest}
