package studio.sim

import studio.engine.director.DirectorMode
import studio.engine.director.TimePolicy
import studio.engine.phone.Phones
import studio.engine.query.interactionView
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.declared
import studio.engine.world.Ctx
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack

/** A robot drives visible actions only. Its independent replay model supplies answer keys to the policy. */
@Suppress("LongParameterList") // The last two have a default. After a reload [step] is where the saved evening stands.
internal class LiveSession(
    private val session: TitleSession,
    private val title: TitlePack,
    private val pack: EpisodePack,
    private val advance: (Long) -> Unit,
    step: Step = Vm.run(pack, World.start(title, pack)),
    private val observe: (Input) -> Unit = {},
) {
    private val written = mutableMapOf<Int, Emit.ItemAdded>()
    private var current = step.also(::note)

    val world: World get() = current.world

    /** Every row its own model has written so far, by number, with the operation behind it. */
    val rows: Map<Int, Emit.ItemAdded> get() = written

    private fun note(step: Step) {
        step.emits.filterIsInstance<Emit.ItemAdded>().associateByTo(written) { it.item.seq }
    }

    /** He lets a clock run out once in a while, whatever [policy] says. On a road that is [known] he waits only where it waits. */
    fun run(
        policy: Policy<Input>,
        rng: Rng,
        known: Boolean = false,
    ): SessionRun {
        session.intent(Intent.Resume)
        return SessionBot<Ctx, Input>(
            state = { frame(rng) },
            advance = advance,
            unlock = { ctx ->
                val notice =
                    session.state.value.director.notices
                        .lastOrNull { it.context == ctx }
                session.intent(Intent.Unlock(notice))
            },
            focus = { session.intent(Intent.Focus(it)) },
            play = ::play,
            wait = ::wait,
        ).run(if (known) policy else WaitPolicy(policy), rng)
    }

    private fun frame(rng: Rng): SessionFrame<Ctx, Input> {
        val state = session.state.value
        val director = state.director
        val active =
            director.mode == DirectorMode.IDLE && !director.locked && director.gate == null &&
                state.view.revealed == current.world.seq
        val ready = Input.Send.takeIf { active && director.ready != null }
        val moves =
            if (active && (current.block != Block.NeedsSend || ready != null)) {
                VmMoves.valid(
                    pack,
                    current,
                    rng.fork(state.view.revealed.toString()),
                    title.manifest.vocab,
                )
            } else {
                emptyList()
            }
        return SessionFrame(
            state.view.revealed,
            attention(state),
            ready,
            moves,
            terminal(state.status, state.lastRejection != null),
        )
    }

    /** What he could do now. Empty while the story runs. */
    fun moves(rng: Rng): List<Move<Input>> = frame(rng).moves

    private fun attention(state: SessionState): SessionAttention<Ctx> {
        val director = state.director
        val notices = director.notices.map { it.context }
        val canUnlock = director.locked && director.mode == DirectorMode.IDLE && notices.isEmpty()
        val chats =
            if (notices.isEmpty() || director.locked) {
                emptyList()
            } else {
                title.cast.threads
                    .map { OpContext.InThread(it.id) }
                    .filter { Phones.holds(state, it) && state.view.items(it).isNotEmpty() }
            }
        return SessionAttention(director.locked, notices, director.focus, canUnlock, chats)
    }

    private fun terminal(
        status: SessionStatus,
        rejected: Boolean,
    ): Stop? =
        when {
            status == SessionStatus.EPISODE_ENDED -> Stop.ENDED
            status == SessionStatus.FAULTED || rejected -> Stop.FAULTED
            else -> null
        }

    /** He looks at the question until its time is over. Where nothing runs, he lets it pass himself. */
    private fun wait(input: Input): Long? {
        if (input !is Input.Timeout) return null
        look(world.interactionView(pack, input.interaction)?.context)
        observe(input)
        val state = session.state.value
        val left = checkNotNull(state.director.deadline) { "The question has no clock on the screen" }.remainingMs
        val waited = if (state.director.timePolicy == TimePolicy.Untimed) NOW else left
        if (waited == NOW) session.letPass(state)
        advance(waited)
        check(
            session.state.value.director.deadline
                ?.interaction != input.interaction,
        ) { "The time is over, not the question" }
        current = requireNotNull(Vm.apply(pack, current.world, input).getOrNull()).also(::note)
        return waited
    }

    private fun look(focus: Ctx?) {
        if (focus != null && focus != session.state.value.director.focus) {
            session.intent(Intent.Focus(focus))
            advance(NOW)
        }
    }

    fun play(input: Input) {
        val action = action(input)
        look(destination(action))
        observe(action)
        session.intent(Intent.Play(action))
        current = requireNotNull(Vm.apply(pack, current.world, action).getOrNull()).also(::note)
    }

    private fun action(input: Input): Input {
        val target = (input as? Input.Submit)?.target as? Target.Pick ?: return input
        val view = current.world.interactionView(pack, input.interaction) ?: return input
        val declared = pack.interactions[view.index].declared(target)
        return if (declared is Target.Thread && declared in view.actTargets) Input.Act(declared) else input
    }

    private fun destination(input: Input): Ctx? {
        val world = current.world
        return when (input) {
            is Input.Act -> {
                (input.target as? Target.Thread)?.let { OpContext.InThread(it.id) }
            }

            is Input.Submit -> {
                val message = input.target as? Target.Message
                if (message != null && message.thread in world.threads) {
                    OpContext.InThread(message.thread)
                } else {
                    world.interactionView(pack, input.interaction)?.context
                }
            }

            is Input.Choose -> {
                world.interactionView(pack, input.interaction)?.context
            }

            is Input.Present -> {
                world.interactionView(pack, input.interaction)?.context
            }

            is Input.Dismiss -> {
                world.interactionView(pack, input.interaction)?.context
            }

            else -> {
                null
            }
        }
    }

    private companion object {
        const val NOW = 0L
    }
}
