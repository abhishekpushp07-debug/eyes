package studio.sim

import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Ctx
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

/** A robot drives visible actions only. Its independent replay model supplies answer keys to the policy. */
internal class LiveSession(
    private val session: TitleSession,
    private val title: TitlePack,
    private val pack: EpisodePack,
    private val advance: (Long) -> Unit,
) {
    private var current = Vm.run(pack, World.start(title, pack))

    fun run(
        policy: Policy<Input>,
        rng: Rng,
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
        ).run(policy, rng)
    }

    private fun frame(rng: Rng): SessionFrame<Ctx, Input> {
        val state = session.state.value
        val director = state.director
        val notices = director.notices.map { it.context }
        val canUnlock = director.locked && director.mode == DirectorMode.IDLE && notices.isEmpty()
        val focus = SessionAttention(director.locked, notices, director.focus, canUnlock)
        val active =
            director.mode == DirectorMode.IDLE && !director.locked && director.gate == null &&
                state.view.revealed == current.world.seq
        val ready = Input.Send.takeIf { active && director.ready != null }
        val moves =
            if (active && current.block != Block.NeedsSend) {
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
            focus,
            ready,
            moves,
            terminal(state.status, state.lastRejection != null),
        )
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

    private fun play(input: Input) {
        session.intent(Intent.Play(input))
        current = requireNotNull(Vm.apply(pack, current.world, input).getOrNull())
    }
}
