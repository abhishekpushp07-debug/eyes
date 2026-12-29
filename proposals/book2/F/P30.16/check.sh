#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-$(cd "$here/../../../.." && pwd)}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
cp="$cp$SERIAL"
model="$root/script/model/src/main/kotlin/studio/script/model"
phone="$root/ui/phone/src/main/kotlin/studio/ui/phone"
for file in plugin/SurfaceHost shell/QuestionBar shell/PhoneUiState scene/SceneUi; do
    sed '/^import androidx.compose/d; /^@Immutable/d; /^@Stable/d' "$phone/$file.kt" > "$out/${file##*/}.kt"
done
# Exercise the synchronous SurfaceLayer constructor. Omit unrelated registry and async factory.
sed '/^import studio.kernel.Registry/d; /^internal fun .*Registry/,/ ?: card$/d; /^    companion object {/,/^    }$/d' \
    "$phone/shell/SurfaceLayer.kt" > "$out/SurfaceLayer.kt"
cat > "$out/Compose.kt" <<'KOTLIN'
package androidx.compose.runtime
fun <T> snapshotFlow(block: () -> T): kotlinx.coroutines.flow.Flow<T> = error("unexpected async observer")
KOTLIN
# Keep the shell reducer and navigation branches intact, using copy-on-write lists in this JVM check.
cat > "$out/Lists.kt" <<'KOTLIN'
package kotlinx.collections.immutable
typealias ImmutableList<T> = List<T>
class PersistentList<out T>(private val values: List<T>) : List<T> by values {
    fun adding(value: @UnsafeVariance T) = PersistentList(values + value)
    fun removingAt(index: Int) = PersistentList(values.filterIndexed { i, _ -> i != index })
}
fun <T> persistentListOf(vararg values: T) = PersistentList(values.toList())
KOTLIN
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,Slug,Fold,Hash,FlagExpr,StoryTime}.kt \
    "$model"/{IdSerializers,FrozenCollections,ir/IrSerializers}.kt \
    "$here/../P30.02/script/model/src/main" "$here/../P30.06/ui/phone/src/main" \
    "$here/../P30.07/ui/phone/src/main" "$phone/shell/PhoneReducer.kt" "$out"/*.kt "$here/ui"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.ui.phone.SceneSurfacesTest
