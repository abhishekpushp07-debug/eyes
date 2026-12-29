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
sed -n -e '/^package /p' -e '/^public enum class SurfaceStyle /p' "$phone/plugin/SurfaceHost.kt" > "$out/Style.kt"
sed -n -e '/^package /p' -e '/^import .*SurfaceStyle$/p' -e '/^internal data class SurfaceRequest</,/^)/p' \
    "$phone/shell/SurfaceLayer.kt" > "$out/Request.kt"
sed '/^import androidx.compose/d; /^@Immutable/d' "$phone/shell/QuestionBar.kt" > "$out/Bar.kt"
sed '/^import androidx.compose/d; /^@Immutable/d' "$phone/scene/SceneUi.kt" > "$out/SceneUi.kt"
# This check reads immutable inputs without depending on the Android collection implementation.
cat > "$out/Lists.kt" <<'KOTLIN'
package kotlinx.collections.immutable
typealias ImmutableList<T> = List<T>
fun <T> persistentListOf(vararg values: T): List<T> = values.toList()
KOTLIN
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,Slug,Fold,Hash,FlagExpr,StoryTime}.kt \
    "$model"/{IdSerializers,FrozenCollections,ir/IrSerializers}.kt \
    "$here/../P30.02/script/model/src/main" "$here/../P30.06/ui/phone/src/main" \
    "$here/../P30.07/ui/phone/src/main" "$out"/*.kt "$here/ui"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.ui.phone.SceneSurfacesTest
