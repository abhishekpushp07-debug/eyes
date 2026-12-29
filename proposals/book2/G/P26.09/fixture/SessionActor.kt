package studio.engine.session

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import studio.engine.director.*
import studio.engine.query.AppHistory
import studio.engine.vm.*
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.script.model.AppDef
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

class Pack(val interactions: List<InteractionDef>) {
    var transition: (Input) -> Step = { error("unexpected reducer") }
}

class Option(val index: Int, val tried: Boolean = false)
class InteractionView(
    val index: Int,
    val present: Presentation,
    val context: Ctx,
    val options: List<Option> = emptyList(),
) {
    val actTargets = emptyList<Target>()
    val dismissible = false
}

class View(
    val raw: World,
    val revealed: Int,
    val pack: Pack?,
    val interaction: InteractionView?,
    val visible: Map<Ctx, List<Item>>,
) {
    fun items(context: Ctx): List<Item> = visible[context].orEmpty()
    val offers = emptySet<PinId>()
}

class Title(val manifest: Manifest)
class Manifest(val apps: List<AppDef>)

// The spy can deliver duplicate or contradictory callbacks. The mounted path uses the pinned mailbox.
class Actor(initial: SessionState, mounted: Boolean = false, persistent: Boolean = false) {
    class Request(val source: SessionState, val input: Input, val completed: (Boolean, String?) -> Unit)

    val current = MutableStateFlow(initial)
    private val live = if (mounted) SessionActor(initial, persistent) else null
    internal val appHistory = live?.appHistory ?: AppHistory()
    val state = live?.output?.state ?: current
    val requests = mutableListOf<Request>()
    fun playFrom(expected: SessionState, input: Input, completed: (Boolean, String?) -> Unit) {
        if (live != null) live.playFrom(expected, input, completed)
        else requests.add(Request(expected, input, completed))
    }

    fun begin(step: Step, restoring: Boolean = false) {
        val engine = checkNotNull(live)
        engine.begin(step, if (restoring) Boot() else null)
    }

    fun drain() = runBlocking { checkNotNull(live).mailbox.receive().invoke() }
    fun cancel() = checkNotNull(live).mailbox.cancel()
    fun pause() = checkNotNull(live).loop.state.let { it.value = it.value.copy(mode = DirectorMode.PAUSED) }
    fun advance() = runBlocking { checkNotNull(live).run { loop.playback.finish(); publish() } }
    fun inputs() = checkNotNull(live).journal.inputs.toList()

    // Keep the same immutable publication, owner and count that a writer would return to committed().
    fun capture(): () -> Unit {
        val engine = checkNotNull(live)
        val owner = engine.run
        val frame = engine.output.current
        val count = engine.journal.inputs.size
        return {
            engine.complete(owner, count, frame, SaveHealth.OK)
            drain()
        }
    }

    fun apply(input: Input) = runBlocking { checkNotNull(live).apply(input) }
    fun offer(frame: SessionState) = checkNotNull(live).output.offer(frame)
    fun fail() {
        val engine = checkNotNull(live)
        val failure = SaveHealth.FAILING()
        checkNotNull(engine.saving).health = failure
        engine.complete(engine.run, engine.journal.inputs.size, engine.output.current, failure)
        drain()
    }

    fun seed(frame: SessionState, request: Step, answer: Step, at: StoryInstant, choice: Input.Choose, count: Int) {
        appHistory.begin(request, false)
        appHistory.publish(frame, request.emits.size)
        appHistory.append(answer, choice, World(clock = at))
        appHistory.publish(frame, count)
    }
}

internal class Boot
internal class Index {
    fun append(step: Step) = Unit
    fun canSaveArchive(frame: SessionState, input: Input.SavePin): Boolean = error("unrelated input")
}

internal fun SessionState.hasPinRoom() : Boolean = error("unrelated input")
internal fun World.replyLine(pack: Pack, ask: Int, option: Int): String? = null
internal fun SessionState.advance(
    screen: DirectorState, world: World, episode: Pack, restart: Boolean, accepted: Boolean,
): SessionState {
    val next = View(world, screen.revealed, episode, world.question, view.visible)
    return copy(view = next, director = screen, playback = if (restart) playback.inc() else playback)
}

internal enum class SessionNotice { RESTORED_FROM_BACKUP }
internal class Storage(val boot: Restore?)
internal class Restore(val notice: SessionNotice?)
internal class Saving {
    var health: SaveHealth = SaveHealth.OK
    fun flush(): Boolean = error("no storage")
}
internal fun SessionState.restoring(boot: Restore?, recap: Recap?) = this
internal fun SessionState.justEnded(previous: SessionState) = false
sealed interface SaveHealth { data object OK : SaveHealth; class FAILING : SaveHealth }
internal fun SessionState.acknowledge(count: Int, health: SaveHealth) = copy(committedInputs = count, saveHealth = health)
