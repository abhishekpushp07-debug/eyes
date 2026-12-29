#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
ui=${PIN:-$root}/ui
phone=$ui/phone/src/main/kotlin/studio/ui/phone/notify
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
# Read only the phone's notice types and sound-token adapter, leaving Compose out of this JVM check.
sed -n -e '/^package /p' -e '/^internal enum class NoticeSound /p' -e '/^internal enum class NoticeHaptic /p' \
    -e '/^internal data class NotifyCue(/,/^)/p' "$phone/NotifyCues.kt" > "$out/NotifyCue.kt"
sed -n -e '/^package /p' -e '/^import studio.ui.kit.tokens.Sounds$/p' \
    -e '/^internal val NoticeSound.token:/,/^        }/p' "$phone/NotificationHaptics.kt" > "$out/Tokens.kt"
cp=$(printf '%s:' "$LIB"/*.jar)
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt \
    "$ui/kit/src/main/kotlin/studio/ui/kit/tokens/Sounds.kt" "$out/NotifyCue.kt" "$out/Tokens.kt" "$here/src"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.ui.phone.AppTonesTest
