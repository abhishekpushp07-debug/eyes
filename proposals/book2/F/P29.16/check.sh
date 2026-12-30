#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-$(cd "$here/../../../.." && pwd)}
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
model="$root/script/model/src/main/kotlin/studio/script/model"
sed -e '/^import androidx.compose.runtime.Immutable$/d' -e '/^[[:space:]]*@Immutable$/d' \
    "$root/apps/chat/src/main/kotlin/studio/apps/chat/ChatRoutes.kt" > "$out/ChatRoutes.kt"
# Keep the actual dispatch and stack transition. The JVM has neither Compose nor Android tracing.
phone="$root/ui/phone/src/main/kotlin/studio/ui/phone"
for file in PhoneUiState PhoneReducer ShellRestore; do
    sed '/^import androidx\./d; /^import kotlinx\./d; /^@Immutable$/d' "$phone/shell/$file.kt" > "$out/$file.kt"
done
cp "$phone/shell/PhoneNavigator.kt" "$out"
{
    echo 'package studio.ui.phone.shell'
    echo 'import studio.kernel.AppId'
    echo 'import studio.kernel.ThreadId'
    sed -n '/^internal class ShellController</,/^}/p' "$phone/shell/ShellLayers.kt" |
        sed '/Trace\./d; /fun synchronize(frame:/d'
    sed -n '/^private class AttachedNavigator</,/^}/p' "$phone/plugin/SessionPhoneHost.kt" |
        sed 's/^private class/internal class/'
} > "$out/Shell.kt"
{
    sed -n '/^package /p; /^import studio.kernel\./p; /^internal class ChatPlugin(/,/^    }/p' \
        "$root/apps/chat/src/main/kotlin/studio/apps/chat/ChatPlugin.kt" | sed 's/\.toPersistentSet()/\.toSet()/'
    echo '}'
} > "$out/ChatPlugin.kt"
# P29.04 NumberDirectory.fromCast needs the actual Contact declaration and its defaults.
awk '
    /^@file:|^package |^import kotlinx|^import studio.kernel.(AssetId|ContactId)$/ { print }
    /^@Serializable$/ { block++ }
    /^private fun ValidationScope/ { exit }
    block >= 2 { print }
' "$model/Cast.kt" > "$out/Contact.kt"
grep '^private const val ' "$model/Cast.kt" >> "$out/Contact.kt"
sed -n -e '/^package /p' -e '/import studio.script.model.frozenMap/p' \
    -e '/^public data class SysEvent /,/^}/ { /@/!p; }' "$model/ir/Op.kt" | sed '/^public data class SysEvent/i@ConsistentCopyVisibility' > "$out/Event.kt"
cp=$(printf '%s:' "$LIB"/*.jar)
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp$SERIAL" -d "$out/classes" "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt \
    "$here/../P29.03/src/main" "$here/../P29.04/script/model/src/main" \
    "$here/../P29.14/script/model/src/main/kotlin/studio/script/model/StrangerPolicy.kt" \
    "$here/../P29.14/apps/chat/src/main/kotlin/studio/apps/chat/live/StrangerStrip.kt" \
    "$here/../P29.15/engine/src/main/kotlin/studio/engine/world/Naming.kt" \
    "$model"/{IdSerializers,FrozenCollections}.kt "$out"/*.kt "$here/apps" "$here/check"
java -cp "$out/classes:$cp$SERIAL" org.junit.runner.JUnitCore \
    studio.apps.chat.PersonPageTest studio.apps.chat.PersonPageShotsTest check.PersonNamingTest check.PersonNavigationTest
