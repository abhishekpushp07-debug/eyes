#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-$(cd "$here/../../../.." && pwd)}
source_root=${PINNED:-$root}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
chat="$source_root/apps/chat/src/main/kotlin/studio/apps/chat"
kernel="$source_root/kernel/src/main/kotlin/studio"
model="$source_root/script/model/src/main/kotlin/studio/script/model"
row="$root/apps/chat/src/main/kotlin/studio/apps/chat/list/ThreadRow.kt"
# Compile the pinned JVM declarations without Compose, icons or the UI host.
sed -n '/^package /p; /^internal enum class ChatKind /p' "$root/apps/chat/src/main/kotlin/studio/apps/chat/ChatRoutes.kt" \
    > "$out/ChatRoutes.kt"
sed '/^import androidx/d; /^@Immutable/d; /^internal val LocalChatSkin/,$d' "$chat/Skin.kt" > "$out/Skin.kt"
sed -n '/^package /p; /^public enum class ThreadKind {/,/^}/p' "$model/Threads.kt" > "$out/ThreadKind.kt"
sed -n '/^package /p; /^public enum class ContactKind {/,/^}/p' \
    "$root/script/model/src/main/kotlin/studio/script/model/Cast.kt" > "$out/ContactKind.kt"
{
    sed -n '/^package /p; /^import studio.kernel./p; /^import studio.script.model.ThreadKind/p' "$row"
    sed -n '/^internal enum class Receipt {/,/^    ;$/p' "$row"
    echo '}'
    sed -n '/^internal data class ThreadLabel(/,/^}/p; /^internal data class ThreadRowData(/,/^)/p' "$row"
} > "$out/Row.kt"
sed -n '/^package /p; /^import studio.apps.chat.Skin$/p; /^import studio.apps.chat.list.ThreadLabel$/p
    /^import studio.script.model.ThreadKind$/p; /^internal data class HeaderState(/,/^internal class HeaderActions(/{
    /^internal class HeaderActions(/!p; }
    /^internal fun HeaderState.subtitle(/,/^    }$/p' "$chat/thread/ThreadHeader.kt" > "$out/Header.kt"
for file in "$chat/composer/ComposerState.kt" "$chat/timeline/BubbleSpec.kt"; do
    sed '/^import androidx/d; /^@Immutable/d' "$file" > "$out/$(basename "$file")"
done
cp=$(printf '%s:' "$LIB"/*.jar)
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp$SERIAL" -d "$out/classes" "$out"/*.kt \
    "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,Fold,StoryTime}.kt \
    "$kernel"/kernel/{Log,Lexicon,Graphemes,EmojiTable}.kt "$kernel"/logging/{Log,MissingKeyLog}.kt \
    "$here/../P29.04/script/model/src/main" "$here/../P29.09/src/main" \
    "$here/apps/chat/src/main/kotlin/studio/apps/chat/skin/MessagesSkin.kt" "$here/apps/chat/src/test"
java -cp "$out/classes:$cp$SERIAL" org.junit.runner.JUnitCore \
    studio.apps.chat.MessagesSkinTest studio.apps.chat.MessagesSkinShotsTest
