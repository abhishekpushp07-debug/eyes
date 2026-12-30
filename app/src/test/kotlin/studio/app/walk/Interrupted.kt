package studio.app.walk

import studio.app.Disturbance
import studio.app.SlicePlayer
import studio.app.disturb
import studio.engine.session.SessionStatus
import studio.sim.walk.WalkPlan

/**
 * Life comes between two answers: the process dies, the phone turns, the writing grows, the night comes, the app sleeps for
 * an hour. At every [every]th stop one of [kinds], in turn. The story goes on as if nothing had been.
 */
internal class Interrupted(
    private val player: SlicePlayer,
    private val every: Int = ALWAYS,
    private val kinds: List<Disturbance> = Disturbance.entries,
) : AtStop {
    private var turn = FIRST

    override fun stop(
        plan: WalkPlan,
        answer: Int,
    ) {
        if (answer % every != FIRST || player.state.status != SessionStatus.PLAYING) return
        val kind = kinds[turn++ % kinds.size]
        val before = player.session.debugHash()
        player.disturb(kind) {
            if (player.session.debugHash() != before) throw Lost("The story has moved while this happened: $kind")
        }
    }

    private companion object {
        const val FIRST = 0
        const val ALWAYS = 1
    }
}
