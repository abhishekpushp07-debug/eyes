# Sourced by check.sh. Keep the mounted actor, command, and director logic pinned to the checked files.
patch -s --fuzz=0 -o "$out/Actor.source" "$session/SessionActor.kt" < producer/SessionActor.patch
patch -s --fuzz=0 -o "$out/State.source" "$session/SessionState.kt" < producer/SessionState.patch
patch -s --fuzz=0 -o "$out/SessionPublication.kt" "$session/SessionPublication.kt" < producer/SessionPublication.patch
patch -s --fuzz=0 -o "$out/Title.source" "$session/TitleSession.kt" < producer/TitleSession.patch
{
    echo 'package studio.engine.session'
    echo 'import studio.engine.director.*'
    echo 'import studio.engine.vm.*'
    echo 'import studio.engine.world.World'
    echo 'import studio.script.model.ir.*'
    echo 'import kotlinx.coroutines.channels.Channel'
    echo 'import kotlinx.coroutines.flow.StateFlow'
    sed -n '/^public enum class SessionStatus/p' "$session/SessionState.kt"
    echo 'internal const val INITIAL = 0'
    echo 'data class SessionState(val view: View, val director: DirectorState, val status: SessionStatus,'
    echo '    val playback: Long = 0L, val restoredRecap: Recap? = null, val lastRejection: studio.kernel.Problem? = null,'
    echo '    val committedInputs: Int = 0, val saveHealth: SaveHealth = SaveHealth.OK) {'
    sed -n '/^    @get:JvmSynthetic/,/^    internal var appDisclosure:/p; /^    public val interaction:/p; /^    public val decisionContext:/,/^        }/p' "$out/State.source"
    echo '}'
    echo 'class TitleSession(private val actor: Actor, private val title: Title) {'
    sed -n '/^    internal fun appDisclosure(/p; /^    internal fun hasApp(/p; /^    public fun playFrom(/,/^    }/p; /^    public val state:/p' "$out/Title.source"
    echo '}'
    sed -n '/^internal fun interface SessionCommand/,/^private suspend fun SessionActor.tapMounted/{ /^private suspend/!p; }' "$session/SessionPlayback.kt"
    sed -n '/^internal val Input.bookmarkSeq/,/^internal fun RevealLoop.navigate/{ /^internal fun RevealLoop.navigate/!p; }' "$session/Navigation.kt"
    sed -n '/^internal fun SessionState.allows(/,/^private fun SessionState.acceptsProof(/{ /^private fun SessionState.acceptsProof(/!p; } ; /^private fun InteractionView.offers(/,$p' "$session/MountedControls.kt"
    cat <<'KOTLIN'
private fun SessionState.acceptsProof(prompt: InteractionView, input: Input.Present): Boolean = error("not a proof")
private fun SessionState.canAsk(prompt: InteractionView, input: Input.Hint): Boolean = error("not a hint")
private typealias SessionFileIndex = Index
internal class SessionActor(initial: SessionState, persistent: Boolean) {
    val output = SessionPublication(initial, persistent)
    var run = 0
    val episode = checkNotNull(initial.view.pack)
    val loop = RevealLoop(initial.director)
    val mailbox = sessionMailbox()
    var journal = Journal()
    var world = initial.view.raw
    val opening = world
    val files = Index()
    val mediaOrigins = Index()
    val storage: Storage? = null
    val saving = if (persistent) Saving() else null
    fun save(replacement: Boolean) = Unit
    fun tapMounted(director: DirectorState): Boolean = error("not a send")
KOTLIN
    sed -n '/^    val appHistory =/p' "$out/Actor.source"
    sed -n '/^    private fun committed(/,/^    }/p' "$out/Actor.source"
    echo '    fun complete(owner: Int, count: Int, frame: SessionState, health: SaveHealth) = committed(owner, count, frame, health)'
    echo '    fun begin(step: Step, boot: Boot?) {'
    echo '        run++'
    sed -n '/^        appHistory.begin(/p' "$out/Actor.source"
    echo '        loop.onStep(step)'
    echo '        appHistory.publish(output.current, loop.playback.progress.completed)'
    echo '    }'
    sed -n '/^    suspend fun apply(/,/^    }/p; /^    suspend fun publish(/,/^    }/p' "$out/Actor.source"
    echo '}'
} > "$out/Shell.kt"

{
    echo 'package studio.engine.director'
    echo 'import kotlinx.coroutines.flow.MutableStateFlow'
    echo 'import studio.engine.vm.*'
    echo 'import studio.engine.world.*'
    sed -n '/^internal class Progress(/,/^}/p; /^internal fun Playback.scheduleEmits(/,/^private const val START/p' "$dir/RestorePlayback.kt"
    echo 'internal class RevealLoop(initial: DirectorState) {'
    echo '    val state = MutableStateFlow(initial)'
    echo '    val playback = Playback(state)'
    echo '    fun focus(ctx: Ctx) { state.value = state.value.copy(focus = ctx) }'
    echo '    fun onStep(step: Step) { playback.scheduleEmits(step); playback.finish() }'
    echo '    fun sync() = Unit'
    echo '    fun restoreSend(world: World) = Unit'
    sed -n '/^    internal inline fun <T> checkpoint(/,/^        }/p' "$dir/RevealLoop.kt"
    echo '}'
} > "$out/Loop.kt"
