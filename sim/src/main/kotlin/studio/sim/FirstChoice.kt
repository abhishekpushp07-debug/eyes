package studio.sim

import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

/** One line, how long somebody typed it and how long it was there to be read. Or, without [seq], a hand. */
internal data class Wait(
    val what: String,
    val seq: Int? = null,
    val typed: Long = 0,
    val stood: Long = 0,
) {
    val ms: Long get() = typed + stood
}

/** The way from the first second of an episode to the first question somebody asks him. */
internal data class FirstChoice(
    val waits: List<Wait>,
) {
    val ms: Long get() = waits.sumOf { it.ms }

    /** The lines to look at first when the way is too long. A writer cannot shorten a hand. */
    val dearest: List<Wait> get() = waits.filter { it.seq != null }.sortedByDescending { it.ms }.take(NAMED)

    fun report(limitMs: Long): String =
        dearest.fold("${seconds(ms)} s to the first choice, limit ${seconds(limitMs)} s") { text, wait ->
            "$text\n${seconds(wait.ms)} s, typed ${seconds(wait.typed)}, stood ${seconds(wait.stood)}  ${wait.what}"
        }

    private fun seconds(ms: Long) = "${ms / SECOND}.${ms % SECOND / TENTH}"

    private companion object {
        const val NAMED = 5
        const val SECOND = 1000
        const val TENTH = 100
    }
}

/**
 * Plays an episode as somebody who reads along, opens what buzzes within a second and never hurries it, on the real
 * session and a virtual clock. The same pack gives the same number everywhere. Until the first question there is one road.
 */
internal class FirstChoiceClock(
    private val session: TitleSession,
    title: TitlePack,
    private val pack: EpisodePack,
    private val advance: (Long) -> Unit,
) {
    private val places =
        title.cast.threads.map { OpContext.InThread(it.id) } +
            title.manifest.apps.map { OpContext.InApp(it.id) } + OpContext.InScene
    private val waits = mutableListOf<Wait>()
    private var revealed = NONE

    /** Somebody types the next line, or a narration that counts as one line is already being read. */
    private var typed = START
    private var early = START
    private var stood = START

    /** Null when the episode ends, breaks or stands still without having asked anything. */
    fun measure(): FirstChoice? {
        session.intent(Intent.Resume)
        advance(START)
        while (typed + early + stood < STANDSTILL) {
            val state = session.state.value
            note(state)
            if (state.status != SessionStatus.PLAYING) return null
            if (asks(state)) {
                settle()
                return FirstChoice(waits)
            }
            if (!act(state)) step(state)
        }
        return null
    }

    /** Lines that arrive in the same instant cost the first of them its typing, and the last of them stands. */
    private fun note(state: SessionState) {
        val now = state.view.revealed
        if (now <= revealed) return
        settle()
        val first = revealed.inc()
        waits += Wait(state.words(first), first, typed, early)
        for (seq in first.inc()..now) waits += Wait(state.words(seq), seq)
        typed = START
        early = START
        revealed = now
    }

    /** What was waited belongs to what stood there meanwhile, not to the line that came after it. */
    private fun settle() {
        if (stood == START) return
        val last = waits.removeLastOrNull() ?: Wait("before the first line")
        waits += last.copy(stood = last.stood + stood)
        stood = START
    }

    private fun asks(state: SessionState): Boolean {
        val question = state.interaction ?: return false
        val open = state.director.mode == DirectorMode.IDLE && !state.director.locked && state.director.gate == null
        return open && pack.interactions[question.index].options.size > ONE
    }

    /** What a hand has to do before the story goes on. */
    private fun act(state: SessionState): Boolean {
        val director = state.director
        val notice = director.notices.lastOrNull()
        val away = notice != null && director.focus != notice.context
        val (what, intent) =
            when {
                director.locked && director.mode == DirectorMode.IDLE -> "unlocking" to Intent.Unlock(notice)
                director.locked -> return false
                away -> "opening a message" to Intent.Focus(notice.context)
                director.ready != null -> "sending" to Intent.Play(Input.Send)
                else -> return false
            }
        settle()
        advance(HAND)
        waits += Wait(what, stood = HAND)
        session.intent(intent)
        advance(START)
        return true
    }

    private fun step(state: SessionState) {
        val director = state.director
        val reading =
            director.scene
                ?.partialBeats
                .orEmpty()
                .isNotEmpty() || director.threadBeats != null
        advance(POLL)
        when {
            director.typing.isNotEmpty() -> typed += POLL
            reading -> early += POLL
            else -> stood += POLL
        }
    }

    private fun SessionState.words(seq: Int): String {
        val item = places.firstNotNullOfOrNull { place -> view.items(place).firstOrNull { it.seq == seq } }
        return when (item) {
            is Item.Bubble -> item.body.readable()
            is Item.Narration -> item.beats.joinToString(" ")
            is Item.SceneHeader -> "scene ${item.place}"
            null -> "line $seq"
            is Item.Pill -> item.event.kind
            else -> item::class.simpleName.orEmpty()
        }
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val START = 0L
        const val POLL = 10L
        const val HAND = 1_000L
        const val STANDSTILL = 300_000L
    }
}
