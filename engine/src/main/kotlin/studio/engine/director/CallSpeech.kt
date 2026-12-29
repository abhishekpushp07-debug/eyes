package studio.engine.director

import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.ir.EpisodePack
import studio.script.model.story.CallReel
import studio.script.model.story.CallScript
import studio.script.model.story.VideoCall.Piece

/** No timer ends this wait. Only his tap does. */
internal const val UNTIL_TAP_MS = Long.MAX_VALUE

/** Who is speaking on the line, and how long it takes. The film of a call has a say in it, and without one nothing changes. */
internal class CallSpeech(
    private val pack: EpisodePack,
    private val book: CallBook,
    private val pacing: PacingMath,
    private val clocks: ClockTrack,
    private val now: () -> Long,
) {
    /** The last voice of this call. */
    var voice: ContactId? = null
        private set
    private var owedMs = ZERO_MS
    private var film = FilmTrack()
    private var filmAt = ZERO_MS
    private var resting = false
    private var reel: CallReel? = null

    /** Where the piece that began last stands. Null without a film. */
    var piece: Int? = null
        private set
    private var face: Piece? = null
    private var lines = emptyList<Int>()

    fun open(call: CallScript?) {
        voice = null
        owedMs = ZERO_MS
        reel = call?.takeIf { it.video != null }?.let { CallReel(pack, it, book.me) }
        face = null
        piece = null
        restart()
        reach(call?.opensAt)
    }

    /** Nobody comes back into the middle of a clip. The face that waits is there again. */
    fun restart() {
        film = FilmTrack()
        filmAt = now()
        lines = emptyList()
        face?.let(film::show)
    }

    fun reach(pc: Int?) {
        val piece = pieceAt(pc) ?: return
        if (piece.loop) face = piece else lines = reel?.lines(piece).orEmpty()
        running().show(piece)
        this.piece = pc
    }

    /** The film stands still with the phone. While he thinks it runs on, although no other wait does. */
    fun rest(resting: Boolean) {
        running()
        this.resting = resting
    }

    private fun running(): FilmTrack {
        val before = filmAt
        filmAt = now()
        if (!resting) film.elapse(filmAt - before)
        return film
    }

    /** A sentence is on the screen, and nobody has waited for its end yet. */
    val speaks: Boolean get() = owedMs > ZERO_MS

    /**
     * How long [line] lasts for the player. The lines of one clip share its length. Who has asked for more time has it here
     * as well, and who has stopped every clock hears the voice at its own pace and goes on with a tap.
     */
    fun say(
        line: Item.Bubble,
        at: Int?,
        pace: Pace,
    ): Long {
        val natural = book.speechMs(line.body)
        val lasts = if (at in lines) running().caption(natural, lines.sumOf(book::speechMs)) else natural
        voice = line.from
        owedMs = pacing.scale(lasts, pace)
        return owedMs * clocks.policy.allowance
    }

    /** What the sentence on the screen still needs. It is asked again when he changes his mind about the clocks. */
    fun owed(): Long =
        when {
            !speaks -> ZERO_MS
            clocks.policy == TimePolicy.Untimed -> UNTIL_TAP_MS
            else -> owedMs * clocks.policy.allowance
        }

    /** It is waited for once. */
    fun heard() {
        owedMs = ZERO_MS
    }

    /** The same voice goes on at once, and his own line is already there. */
    fun before(
        event: Emit.ItemAdded,
        pace: Pace,
    ): Long {
        val who = (event.item as? Item.Bubble)?.from
        val natural = owed()
        if (who == null || book.onTheLine(event.context) == null) return natural
        return if (who == voice || who == book.me) joint(event.pc, natural) else pause(event.pc, pace, natural)
    }

    /** Half a second, and a filmed answer begins where her waiting face ends. */
    fun pause(
        at: Int?,
        pace: Pace,
        afterMs: Long = ZERO_MS,
    ): Long =
        if (afterMs ==
            UNTIL_TAP_MS
        ) {
            afterMs
        } else {
            joint(at, afterMs + pacing.scale(book.speech.answerPauseMs.toLong(), pace))
        }

    private fun joint(
        at: Int?,
        naturalMs: Long,
    ): Long = if (naturalMs != UNTIL_TAP_MS && pieceAt(at)?.loop == false) running().joint(naturalMs) else naturalMs

    private fun pieceAt(pc: Int?): Piece? = pc?.let { reel?.at(it) }
}
