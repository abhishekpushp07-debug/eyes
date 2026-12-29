#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-$(cd "$here/../../../.." && pwd)}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
shell="$root/ui/phone/src/main/kotlin/studio/ui/phone/shell"
sed '/^import androidx.compose/d; /^@Immutable/d' "$shell/PhoneUiState.kt" > "$out/PhoneUiState.kt"
sed '/^import androidx.compose/d; /^@Stable/d' "$shell/FocusReporter.kt" > "$out/FocusReporter.kt"
# Only substitute the list implementation. Use all decisions in the reference shell reducer.
cat > "$out/Lists.kt" <<'KOTLIN'
package kotlinx.collections.immutable
class PersistentList<out T>(private val values: List<T>) : List<T> by values {
    fun adding(value: @UnsafeVariance T) = PersistentList(values + value)
    fun removingAt(index: Int) = PersistentList(values.filterIndexed { i, _ -> i != index })
}
fun <T> persistentListOf(vararg values: T) = PersistentList(values.toList())
KOTLIN
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" "$here/src" "$out"/*.kt "$shell/PhoneReducer.kt" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt
shots=${SHOTS:-"$out/shots"}
mkdir -p "$shots"
java -Djava.awt.headless=true -Dwatch.shots="$shots" -cp "$out/classes:$cp" org.junit.runner.JUnitCore \
    studio.ui.phone.WatchSkinTest studio.ui.phone.WatchSkinShotsTest
