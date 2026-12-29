#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
# Same selected VM declarations as P29.11. Keep engine-internal access in the host fixture.
sed -n -e '/^package /p' -e '/^public sealed interface Input {/p' \
    -e '/^    public data class Choose(/,/^    ) : Input$/p' \
    -e '/^    public data class Timeout(/,/^    ) : Input$/p' \
    "$root/engine/src/main/kotlin/studio/engine/vm/Input.kt" > "$out/Input.kt"
echo '}' >> "$out/Input.kt"
# Keep the phone's exact visibility rule. The JVM fixture has no Compose annotations.
sed '/^import androidx.compose.runtime.Immutable$/d; /^@Immutable$/d' \
    "$root/ui/phone/src/main/kotlin/studio/ui/phone/shell/QuestionBar.kt" > "$out/QuestionBar.kt"
sed -n -e '/^package /p' -e '/^public data class OptionView(/,/^)/p' \
    "$root/engine/src/main/kotlin/studio/engine/query/InteractionView.kt" > "$out/OptionView.kt"
# Compile the patched consumer from isolated copies. Replace Compose storage and synthetic frame imports only.
path=apps/chat/src/main/kotlin/studio/apps/chat/composer
composer=$root/$path
mkdir -p "$out/$path"
mkdir -p "$out/$path/../live"
cp "$composer"/{SessionControls,OptionTray,LiveConversation}.kt "$out/$path/"
cp "$composer/../live/ChatPlayback.kt" "$out/$path/../live/"
patch --batch --fuzz=0 -d "$out" -p1 < "$here/check/SessionControls.patch"
sed -n -e '/^package /p; /^import kotlinx.coroutines/p; /^import studio.apps.chat.live\./p' \
    -e '/^import studio.engine.vm.Input/p; /^import studio.kernel.ThreadId/p' \
    -e '/^internal class SessionControls(/,/^    private val session = playback.session$/p' \
    -e '/^    fun project(/,/^}$/p' "$out/$path/SessionControls.kt" > "$out/SessionControls.kt"
# Compile playback identity, signals, flow and provider. Exclude only the Compose marker and unrelated proofs.
sed -e '/^import androidx.compose.runtime.Stable$/d; /^@Stable$/d' \
    -e '/^import studio.apps.chat.proof.SubmittedProofs$/d; /^    val submitted by lazy/d' \
    -e 's/import studio.engine.director.DirectorState/import studio.apps.chat.composer.DirectorState/' \
    "$out/$path/../live/ChatPlayback.kt" > "$out/ChatPlayback.kt"
grep -Fq 'rememberSessionControls(playback, playback.deadline)' "$out/$path/LiveConversation.kt"
grep -Fq 'remember(sender, state, deadline)' "$out/$path/LiveConversation.kt"
grep -Fq 'projected.tray?.retire()' "$out/$path/LiveConversation.kt"
# Keep the real command discard handler, visible/current frame split and save acknowledgement.
engine=engine/src/main/kotlin/studio/engine/session
session="$root/$engine"
mkdir -p "$out/$engine"
cp "$session/SessionPublication.kt" "$out/$engine/"
patch --batch --fuzz=0 -d "$out" -p1 < "$here/check/SessionPublication.patch"
# Retain the real serial loop and save callback as extensions on the reduced actor.
{
    echo 'package studio.engine.session'
    echo 'internal suspend fun SessionActor.readCommands() {'
    sed -n '/^                    for (command in mailbox) {/,/^                    }$/p' "$session/SessionActor.kt"
    echo '}'
    sed -n '/^    private fun committed(/,/^    }$/p' "$session/SessionActor.kt" |
        sed 's/^    private fun committed(/internal fun SessionActor.committed(/'
} > "$out/Reader.kt"
grep -Fq 'for (command in mailbox)' "$out/Reader.kt"
# Extract the focus, reveal, playback and option predicates for the synthetic idle reply screen.
{
    echo 'package studio.engine.session'
    echo 'import studio.apps.chat.composer.DirectorState'
    echo 'import studio.apps.chat.composer.InteractionView'
    echo 'import studio.apps.chat.composer.Presentation'
    echo 'import studio.engine.vm.Input'
    sed -n -e '/^private fun SessionState.matches(/,/^}/p' \
        -e '/^private fun InteractionView.offers(/,/^$/p' -e '/^internal fun DirectorState.interactive(/,/^$/p' \
        "$session/MountedControls.kt" | sed 's/^private fun /internal fun /'
} > "$out/Guards.kt"
# Keep the title session's control and state forwarding intact on the reduced constructor.
{
    echo 'package studio.engine.session'
    echo 'import kotlinx.coroutines.flow.StateFlow'
    echo 'import studio.engine.vm.Input'
    echo 'internal class TitleSession(val actor: SessionActor) {'
    sed -n '/^    public fun playFrom(/,/^    }$/p; /^    public val state: StateFlow/p' "$session/TitleSession.kt"
    echo '}'
} > "$out/TitleSession.kt"
sed -n -e '/^package /p; /^import kotlinx.coroutines.channels.Channel/p' \
    -e '/^internal fun interface SessionCommand/,/^    Channel(Channel.UNLIMITED/p' \
    "$session/SessionPlayback.kt" > "$out/Mailbox.kt"
sed -n -e '/^package /p; /^import kotlinx.coroutines.flow/p' \
    -e '/^internal class SessionPublication(/,/^    fun reject(/{ /^    fun reject(/!p; }' \
    -e '/^    fun cue(/,$p' "$out/$engine/SessionPublication.kt" > "$out/SessionPublication.kt"
sed -n -e '/^package /p; /^public sealed interface SaveHealth/,/^}/p' \
    -e '/^internal fun SessionState.acknowledge(/,/^$/p; /^private const val WARN_MS/p' \
    "$session/SaveHealth.kt" > "$out/SaveHealth.kt"
for file in OpenInteraction DirectorInteraction; do
    sed '/^import studio.engine.query/d; /^import studio.engine.director/d; /^import studio.script.model.ir/d' \
        "$composer/$file.kt" > "$out/$file.kt"
done
sed -n -e '/^package /p; /^import studio.kernel.ThreadId/p; /^internal enum class BottomKind/p' \
    -e '/^internal enum class PendingKind/,/^)/p; /^internal data class BottomRequest(/,/^}/p' \
    "$composer/BottomArea.kt" > "$out/BottomRequest.kt"
sed -e '/^import androidx.compose\./d; /^import kotlinx.collections.immutable\./d; /^@Immutable$/d' \
    -e 's/ by mutableStateOf(null)/ = null/; s/ by mutableStateOf<Any?>(null)/: Any? = null/' \
    -e 's/PersistentList/List/g' "$out/$path/OptionTray.kt" > "$out/OptionTray.kt"
sed -n -e '/^package /p' -e '/^internal sealed interface ComposerState {/,/^}/p' \
    "$composer/ComposerState.kt" > "$out/ComposerState.kt"
sed '/^internal class ReturningFlight(/,$d' "$composer/SendFlow.kt" > "$out/SendFlight.kt"
if [[ ${1:-} == --provider ]]; then
    # The lifecycle harness already extracts the same VM, option and visibility declarations.
    mkdir -- "${2:?Supply a new provider fixture directory}"
    rm "$out"/{Input,OptionView,QuestionBar}.kt
    cp "$out"/*.kt "$here"/check/{MailboxFixture,ReplyWorld,SerialDeadline,SessionFixture}.kt "$2/"
    exit 0
fi
# Run the actual observer and registration body against the JVM owner, after provider-only staging.
sed -n -e '/^package /p; /^import kotlinx.coroutines/p; /^import studio.apps.chat.live\./p' \
    -e '/^internal fun rememberSessionControls(/,$p' "$out/$path/SessionControls.kt" |
    sed 's/^internal fun rememberSessionControls(/internal fun ReplyMount.rememberSessionControls(/' > "$out/Mount.kt"
# Exercise both live collectors in their original order, without the rendering tree.
{
    echo 'internal fun ReplyMount.observe(playback: ChatPlayback, controls: SessionControls) {'
    echo '    val sender = remember(controls) { ReplyMount.Sender(playback) }'
    sed -n '/^    val frame = .*session.state.collectAsState/p; /^    val deadline .*deadline.collectAsState/p' \
        "$out/$path/LiveConversation.kt" |
        sed 's/val deadline by \(.*\)/val deadline = \1.value/'
    echo '    observedFrame = frame.value'
    echo '    observedDeadline = deadline'
    echo '}'
} >> "$out/Mount.kt"
cp=$(printf '%s:' "$LIB"/*.jar)
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" "$root"/kernel/src/main/kotlin/studio/kernel/{StoryTime,Ids,Outcome,Problem,SourceRef}.kt \
    "$out"/*.kt "$root/proposals/book2/F/P29.11/src/main" "$here/src" "$here"/check/*.kt
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore \
    studio.apps.chat.DeadlineStripTest studio.apps.chat.DeadlineStripShotsTest studio.apps.chat.DeadlineStripBindingTest
