#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
ui=${PIN:-$root}/ui
phone=$ui/phone/src/main/kotlin/studio/ui/phone/notify
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
# Keep the real table and ringer policy. Exclude Compose and the directed profile reader.
sed -e '/^import androidx.compose.runtime.Stable$/d; /^@Stable$/d' \
    -e '/^    directed:/d; /^    private val edits =/d; /^    fun overrideFor(/d' \
    -e '/^\/\*\* Read only named arrival cells/,$d' "$phone/NotifyCues.kt" > "$out/NotifyCues.kt"
sed -n -e '/^package /p' -e '/^import studio.ui.kit.tokens.Sounds$/p' \
    -e '/^internal val NoticeSound.token:/,/^        }/p' "$phone/NotificationHaptics.kt" > "$out/Tokens.kt"
# Compile the whole proposed reader. Never edit the reference checkout.
bind=$root/script/compiler/src/main/kotlin/studio/script/compiler/bind
patch --batch --fuzz=0 -o "$out/SoundsBinding.kt" "$bind/SoundsBinding.kt" < "$here/compiler/SoundsBinding.patch"
sed -n '/^package /p; /^import kotlinx.serialization.json.Json[APO]/p; /^import studio.kernel.SourceRef/p;
        /^public class BindingBlock /,/^}/p' "$bind/BindingFile.kt" > "$out/BindingBlock.kt"
cp=$(printf '%s:' "$LIB"/*.jar)
java -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -cp "$cp" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt \
    "$ui/kit/src/main/kotlin/studio/ui/kit/tokens/Sounds.kt" "$out"/*.kt "$here/src" "$here/compiler/src" \
    "${BIRTH:-$here/../P29.06}/src/main/kotlin/studio/engine/query/ThreadBirth.kt" "$here/check"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore \
    studio.ui.phone.{AppTonesTest,ThreadBirthTonesTest,ArrivalTonesTest,SoundReaderTest}
