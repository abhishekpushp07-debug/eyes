package studio.sim

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Notice
import studio.engine.director.NoticeKind
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.Rng

/**
 * Plays an episode as somebody who reads along, opens what buzzes within a second, answers at once and right and never
 * hurries it, on the real session. The same pack gives the same numbers everywhere. Until the first question of a first
 * episode there is one road.
 */
internal class EpisodeWalk(
    private val clock: SessionClock,
) {
    private val session = clock.session
    private val hand = LiveSession(session, clock.title, clock.pack, clock::advance, clock.opening())
    private val asked = mutableListOf<Way>()
    private val waits = mutableListOf<Wait>()
    private var revealed = NONE

    /** Somebody types the next line, or a narration that counts as one line is already being read. */
    private var typed = START
    private var early = START
    private var stood = START

    /** When the last line came. A hand that opens or answers the same thing again and again gets nowhere either. */
    private var moved = START

    /** Null when the episode breaks or stands still. */
    fun ways(): EpisodeWays? {
        while (clock.now - moved < STANDSTILL) {
            val state = session.state.value
            note(state)
            when (state.status) {
                SessionStatus.PLAYING -> if (!act(state)) step(state)
                SessionStatus.EPISODE_ENDED -> return EpisodeWays(asked, way())
                else -> return null
            }
            if (state.lastRejection != null) return null
        }
        return null
    }

    private fun way(): Way {
        settle()
        return Way(waits.toList()).also { waits.clear() }
    }

    /** Lines that arrive in the same instant cost the first of them its typing, and the last of them stands. */
    private fun note(state: SessionState) {
        val now = state.view.revealed
        if (now <= revealed) return
        settle()
        for (seq in revealed.inc()..now) {
            val row = hand.rows[seq]
            waits += Wait(row?.item?.words() ?: "line $seq", seq, row?.pc, typed, early)
            typed = START
            early = START
        }
        revealed = now
        moved = clock.now
    }

    /** What was waited belongs to what stood there meanwhile: not to the line that came after it, and not to a hand. */
    private fun settle() {
        if (stood == START) return
        val nothing = if (asked.isEmpty()) "before the first line" else "after his answer"
        val at = waits.indexOfLast { it.seq != null || it.what == nothing }
        if (at < NONE) {
            waits += Wait(nothing, stood = stood)
        } else {
            waits[at] = waits[at].let { it.copy(stood = it.stood + stood) }
        }
        stood = START
    }

    /** What a hand has to do before the story goes on. */
    private fun act(state: SessionState): Boolean {
        val director = state.director
        // A burst from an app is only heard. Opening the app takes nothing off the screen and nothing further.
        val notice = director.notices.lastOrNull { it.kind != NoticeKind.BURST }
        when {
            // A message on the locked phone waits for him as much as an empty lock screen does.
            director.locked && (director.notices.isNotEmpty() || director.mode == DirectorMode.IDLE) -> {
                hand("unlocking") { session.intent(Intent.Unlock(notice)) }
            }

            director.locked -> {
                return false
            }

            // What is asked where he is goes first. Messages that buzz meanwhile can wait, and some only wait for him.
            answer() -> {
                return true
            }

            notice != null && director.canOpen(notice) -> {
                hand("opening a message") { session.intent(Intent.Focus(notice.context)) }
            }

            else -> {
                return false
            }
        }
        return true
    }

    /** A scene does not make way for a message, unless the story waits for just that. */
    private fun DirectorState.canOpen(notice: Notice) =
        focus != notice.context && (scene == null || mode == DirectorMode.WAITING_FOCUS)

    /** He is asked something when he could do more than one thing. Sending and keeping are only a tap. */
    private fun answer(): Boolean {
        val moves = hand.moves(random)
        if (moves.isEmpty()) return false
        val input = FirstRight<Input>().choose(moves, emptyList(), random).input
        if (moves.count { it.kind != MoveKind.SEND && it.kind != MoveKind.CLAIM } > ONE) {
            asked += way()
            hand.play(input)
            clock.advance(START)
        } else {
            hand("a tap") { hand.play(input) }
        }
        return true
    }

    private fun hand(
        what: String,
        act: () -> Unit,
    ) {
        clock.advance(HAND)
        waits += Wait(what, stood = HAND)
        act()
        clock.advance(START)
    }

    private fun step(state: SessionState) {
        val director = state.director
        val reading =
            director.scene
                ?.partialBeats
                .orEmpty()
                .isNotEmpty() || director.threadBeats != null
        clock.advance(POLL)
        when {
            director.typing.isNotEmpty() -> typed += POLL
            reading -> early += POLL
            else -> stood += POLL
        }
    }

    private fun Item.words(): String =
        when (this) {
            is Item.Bubble -> body.readable()
            is Item.Narration -> beats.joinToString(" ")
            is Item.SceneHeader -> "scene $place"
            is Item.Pill -> event.kind
            else -> this::class.simpleName.orEmpty()
        }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val START = 0L
        val random = Rng(START)
        const val POLL = 10L
        const val HAND = 1_000L
        const val STANDSTILL = 300_000L
    }
}

/** Where the evening begins for somebody who brings along what the clock says. */
private fun SessionClock.opening(): Step = Vm.run(pack, World.start(title, pack, carry))
