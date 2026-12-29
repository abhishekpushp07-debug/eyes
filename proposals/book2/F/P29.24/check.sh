#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
# Use the same VM declarations as P29.11 and the receipt constants used by P29.09.
sed -n -e '/^package /p' -e '/^public sealed interface Input {/p' \
    -e '/^    public data class Choose(/,/^    ) : Input$/p' \
    -e '/^    public data class Timeout(/,/^    ) : Input$/p' \
    "$root/engine/src/main/kotlin/studio/engine/vm/Input.kt" > "$out/Input.kt"
echo '}' >> "$out/Input.kt"
sed -n -e '/^package /p' -e '/^internal enum class Receipt {/,/^    ;$/p' \
    "$root/apps/chat/src/main/kotlin/studio/apps/chat/list/ThreadRow.kt" > "$out/Receipt.kt"
echo '}' >> "$out/Receipt.kt"
sed -n -e '/^package /p' -e '/^public data class OptionView(/,/^)/p' \
    "$root/engine/src/main/kotlin/studio/engine/query/InteractionView.kt" > "$out/OptionView.kt"
# Keep the phone's visibility rule without the Compose annotation.
sed '/^import androidx.compose.runtime.Immutable$/d; /^@Immutable$/d' \
    "$root/ui/phone/src/main/kotlin/studio/ui/phone/shell/QuestionBar.kt" > "$out/QuestionBar.kt"
cp=$(printf '%s:' "$LIB"/*.jar)
sources=()
tests=()
if [[ ${1:-} == --return || ${1:-} == --lifecycle ]]; then
    cp+="$SERIAL"
    # Exercise the host navigation and restore paths without Android tracing or logging.
    phone="$root/ui/phone/src/main/kotlin/studio/ui/phone"
    shell="$phone/shell"
    for file in PhoneUiState PhoneReducer ShellRestore; do
        sed '/^import androidx\./d; /^import kotlinx\./d; /^@Immutable$/d' "$shell/$file.kt" > "$out/$file.kt"
    done
    {
        echo 'package studio.ui.phone.shell'
        echo 'import studio.kernel.AppId'
        echo 'import studio.kernel.ThreadId'
        sed -n '/^internal class ShellController</,/^}/p' "$shell/ShellLayers.kt" | sed '/Trace\./d'
        sed -n '/^internal fun <R> PhoneUiState<R>.withDirector(/,/^}/p' "$phone/scene/SceneProjection.kt"
        sed -n '/^internal fun DirectorState.awaitingInput(/,/^$/p; /^internal class SessionNavigation</,/^}/p' \
            "$shell/SessionNavigation.kt" | sed '/Log\.w {/d'
    } > "$out/Host.kt"
    {
        sed -n -e '/^package /p' -e '/^internal enum class NoticeKind {/,/^}/p' \
            -e '/^internal enum class Situation /,/^internal class NotifyCues(/p' -e '/^    overrides: Map</,/^}/p' \
            "$phone/notify/NotifyCues.kt" | sed '/^@Stable$/d'
        echo 'internal class DirectedOverride'
    } > "$out/NotifyCues.kt"
    model="$root/script/model/src/main/kotlin/studio/script/model"
    notify="$root/ui/phone/src/main/kotlin/studio/ui/phone/notify/NotificationCenter.kt"
    sed -n -e '/^package /p' -e '/^public enum class AttentionMode {/,/^}/p' "$model/TitleManifest.kt" > "$out/Mode.kt"
    sed -n -e '/^package /p' -e '/^internal data class Arrival</,/^)/p' \
        -e '/^internal data class NoticeGroup</,/^)/p' "$notify" > "$out/Notices.kt"
    drafts="$root/proposals/book2/F"
    sources=(
        "$root"/kernel/src/main/kotlin/studio/kernel/{Slug,Fold,Hash,FlagExpr}.kt
        "$model"/{IdSerializers,FrozenCollections,ir/IrSerializers}.kt
        "$drafts"/P30.02/script/model/src/main "$drafts"/P30.{04,05}/engine/src/main
        "$drafts"/P30.{06,07,09,10,11}/ui/phone/src/main "$here/return-check"
    )
    tests=(studio.apps.chat.ReturnNoticeTest studio.apps.chat.ShellReturnTest)
fi
if [[ ${1:-} == --lifecycle ]]; then
    # Optional cross-draft check. The chat module has no dependency on the return presenter.
    a="${A_ROOT:?Set A_ROOT to the pinned proposals/book2/A directory}"
    ROOT="$root" bash "$drafts/P29.12/check.sh" --provider "$out/provider"
    sed '/^import androidx\./d' "$shell/ResumeAccess.kt" > "$out/ResumeAccess.kt"
    # ShellFixture already supplies the state delegate used by ResumeAccess.
    sed '/^import kotlin.properties.Delegates$/d; /^internal fun <T> mutableStateOf(/d' \
        "$a/P35.23/deadline/check/Lifecycle.kt" > "$out/Lifecycle.kt"
    sources+=(
        "$out"/provider/*.kt
        "$a"/P35.05/src/main/kotlin/studio/ui/phone/lock/EpisodeOpening.kt
        "$a"/P35.15/src/main/kotlin/studio/ui/phone/lock/MidEpisodeReturn.kt
        "$a"/P35.15/resume/src/main/kotlin/studio/ui/phone/lock/TimedReturn.kt
        "$a"/P35.23/src/main/kotlin/studio/ui/phone/lock/MemoryA11y.kt
        "$a"/P35.23/deadline/src/main/kotlin/studio/ui/phone/shell/ReturnAccess.kt
        "$a"/P35.23/selection/src/main/kotlin/studio/ui/phone/shell/PageReturns.kt
        "$a"/P35.23/timed/src/main/kotlin/studio/ui/phone/lock/AccessibleTimedReturn.kt
        "$here/lifecycle-check"
    )
    tests+=(studio.apps.chat.LifecycleReturnTest)
fi
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" "$root"/kernel/src/main/kotlin/studio/kernel/{StoryTime,Ids,Outcome,Problem,SourceRef}.kt \
    "$out"/*.kt "$root"/proposals/book2/F/P29.{07,11,12}/src/main "$here/src" "$here/check" "${sources[@]}"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore \
    studio.apps.chat.MessengersA11yTest studio.apps.chat.MessengersA11yBindingTest "${tests[@]}"
