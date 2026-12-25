// Fixture timing, milestones and input limits describe this specific regression route.
@file:Suppress("MagicNumber")

package studio.apps.chat

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.director.DirectorMode
import studio.engine.query.ConversationRow
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.Lexicons
import studio.script.model.ThreadKind
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.phone.notify.trackReadExposure
import kotlin.coroutines.ContinuationInterceptor

internal class MomentFrame(
    val state: SessionState,
    val rows: List<ConversationRow>,
)

/** Build the accepted route independently of director timing. Nothing from a pending VM row is displayed. */
internal class EpisodeListRoute {
    private val catalogId = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val root = "build/titles/$catalogId"
    val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$root/title.pack")).getOrNull())
    val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$root/s1/e01.pack")).getOrNull())
    val words = Lexicons.layered(title.lexicon).value
    val app =
        title.manifest.apps
            .single { it.kind == "chat" }
            .id
    val inputs = mutableListOf<Input>()
    val milestones = linkedMapOf<ThreadId, Int>()
    val boundaries = mutableListOf<Int>()
    val finalOrder: List<ThreadId>

    init {
        val groups =
            title.cast.threads
                .filter { it.host == app && it.kind == ThreadKind.GROUP }
                .map { it.id }
        val lastActivity = mutableMapOf<ThreadId, Int>()
        var step = Vm.run(pack, World.start(title, pack))
        while (true) {
            boundaries.add(step.world.seq)
            for (event in step.emits.filterIsInstance<Emit.ItemAdded>()) {
                val thread = (event.context as? OpContext.InThread)?.id ?: continue
                lastActivity[thread] = event.item.seq
                if (thread in groups && milestones.size < 2) milestones.putIfAbsent(thread, event.item.seq)
            }
            if (step.block == Block.Ended) break
            check(inputs.size < 500)
            val input = next(step)
            step = checkNotNull(Vm.apply(pack, step.world, input).getOrNull())
            inputs.add(input)
        }
        check(milestones.size == 2 && milestones.values.last() < step.world.seq)
        // Derive order from emitted items independently of the selector. Empty threads stay in manifest order.
        finalOrder =
            title.cast.threads
                .filter { it.host == app && (it.preexisting || it.id in lastActivity) }
                .sortedByDescending { lastActivity[it.id] }
                .map { it.id }
    }

    private fun next(step: Step): Input {
        val pending = step.world.pending
        pending.offers.keys
            .firstOrNull()
            ?.let { return Input.PinIt(it) }
        val index = pending.optional.firstOrNull() ?: (step.block as? Block.NeedsChoice)?.interaction
        if (index != null) {
            val options = pack.interactions[index].options
            val available = options.indices.filterNot { it in pending.attempt(index).tried }
            val answer =
                available.firstOrNull { options[it].result == ChoiceResult.RIGHT }
                    ?: available.first { options[it].result == ChoiceResult.PARTIAL }
            return Input.Choose(index, answer)
        }
        if (step.block == Block.NeedsSend) return Input.Send
        val page = (step.block as Block.NeedsPage).page
        val definition = pack.pages[page]
        val blanks = definition.lines.flatten().filterIsInstance<PagePart.Blank>()
        return Input.Fill(page, blanks.map { definition.bank.indexOf(it.answer) })
    }
}

/** The newest row of the focused thread is displayed. Only the phone's actual dwell timer may mark it read. */
internal class EpisodeListSession(
    private val route: EpisodeListRoute,
) {
    private val time =
        VirtualDirector({ scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, route.title, route.pack, clock, dispatcher = dispatcher)
        }, { it.state })
    private val session = time.director
    private var latest = emptyList<ConversationRow>()
    private var next = 0
    private var busy = false
    private var thread: ThreadId? = null
    private var reader: Job? = null
    private val shown = MutableStateFlow(emptySet<Long>())

    var firstTyping: SessionState? = null
        private set

    fun play(): Map<ListMoment, MomentFrame> =
        time.use {
            val frames = linkedMapOf<ListMoment, MomentFrame>()
            time.observe(session.selectors.conversationRows) { rows ->
                latest = rows
                if (firstTyping == null && rows.firstOrNull()?.row?.typing == true) {
                    firstTyping = session.state.value.takeIf { it.director.typing.isNotEmpty() }
                }
            }
            time.observe(session.state) { state ->
                check(state.lastRejection == null) { "Rejected action at $next" }
                val pos = route.milestones.values.indexOf(state.view.revealed)
                if (pos >= 0) frames.putIfAbsent(ListMoment.entries[pos], MomentFrame(state, latest))
                if (state.status == SessionStatus.PLAYING) {
                    display(state)
                    if (!busy) react(state)
                }
            }
            time.advanceUntilIdle()
            val end = session.state.value
            check(end.status == SessionStatus.EPISODE_ENDED && next == route.inputs.size)
            check(end.view.revealed == route.boundaries.last())
            reader?.cancel()
            frames[ListMoment.END] = MomentFrame(end, latest)
            check(frames.size == 3)
            frames
        }

    private fun display(state: SessionState) {
        val ctx = (state.director.focus as? OpContext.InThread)?.takeUnless { state.director.locked }
        if (ctx?.id != thread) {
            reader?.cancel()
            thread = ctx?.id
            shown.value = emptySet()
            if (ctx != null) {
                reader = time.scope.launch { session.trackReadExposure(ctx.id, state.playback, time.clock, shown) }
            }
        }
        if (ctx != null) {
            shown.value =
                setOfNotNull(
                    state.view
                        .items(ctx)
                        .lastOrNull()
                        ?.seq
                        ?.toLong(),
                )
        }
    }

    private fun react(state: SessionState) {
        val screen = state.director
        if (screen.mode == DirectorMode.WAITING_FOCUS) {
            val row = screen.notices.lastOrNull() ?: return
            send(1_000L, if (screen.locked) Intent.Unlock(row) else Intent.Focus(row.context))
        } else if (screen.mode == DirectorMode.IDLE && screen.revealed == route.boundaries[next]) {
            val input = route.inputs.getOrNull(next) ?: return
            if (input == Input.Send && screen.ready == null) return
            send(500L, Intent.Play(input))
        }
    }

    private fun send(
        delay: Long,
        action: Intent,
    ) {
        busy = true
        time.after(delay) {
            busy = false
            if (action is Intent.Play) next++
            session.intent(action)
        }
    }
}
