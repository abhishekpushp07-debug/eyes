package studio.surfaces.hearing

import studio.engine.director.DirectorState
import studio.engine.director.TimePolicy
import studio.engine.sitting.SittingReader.ChainVerdict
import studio.engine.sitting.SittingReader.Tender
import studio.engine.sitting.SittingView
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.script.model.story.Sitting

/** Something ends without him: his question, a stretch of real time, or the wait before his own words are sent. */
internal val DirectorState.runsOut: Boolean
    get() = ready?.autoSendRemainingMs != null || (timePolicy != TimePolicy.Untimed && (deadline ?: span) != null)

/** Whether the bench has looked at it. Then the room falls quiet first, whatever the paper is worth. */
internal val Tender.weighed: Boolean get() = this is Tender.Sent || this is Tender.Refused || this is Tender.Unmoved

/**
 * The paper goes back among the others, with its mark, and when it was not taken there is a word that says why. [called] is who is
 * known in the room, and [person] tells the name of somebody from the heading of a paper.
 */
internal fun HearingState.answered(
    tender: Tender,
    lexicon: Lexicon,
    called: Map<ContactId, String>,
    person: (String) -> Boolean = { true },
) {
    word =
        when (tender) {
            is Tender.Late -> {
                lexicon.text(WAIT)
            }

            is Tender.Gone -> {
                lexicon.text(GONE)
            }

            is Tender.OutOfTurn -> {
                called[tender.floor]?.let { lexicon.text(TURN, "name" to it) } ?: lexicon.text(NOT_HIS)
            }

            is Tender.Refused -> {
                tender.verdict.said(lexicon, person)
            }

            else -> {
                null
            }
        }
    val twice = (tender as? Tender.Refused)?.verdict as? ChainVerdict.SameVoice
    if (twice != null) chain?.part(twice.first, twice.second)
    if (tender == Tender.Sent) release()
    table.putBack()
}

/** Somebody is speaking. The paper goes back with its mark, and the bench says why. */
internal fun HearingState.tooSoon(
    lexicon: Lexicon,
    view: SittingView,
) {
    val other = view.seats.firstOrNull { it.who == view.floor && it.side != Sitting.Side.OURS }
    val name = other?.let { view.called[it.who] }
    word = if (name == null) lexicon.text(WAIT) else lexicon.text(TURN, "name" to name)
    table.putBack()
}

/** The reason by name, as far as he can know it. */
private fun ChainVerdict.said(
    lexicon: Lexicon,
    person: (String) -> Boolean,
): String {
    val name = (this as? ChainVerdict.SameVoice)?.voice
    return when {
        this !is ChainVerdict.SameVoice -> lexicon.text(ALONE)
        name == null -> lexicon.text(HAND)
        person(name) -> lexicon.text(VOICE, "name" to name)
        else -> lexicon.text(PAPER, "name" to name)
    }
}

private const val TURN = "hearing.bench.turn"
private const val WAIT = "hearing.bench.wait"
private const val GONE = "hearing.bench.gone"
private const val NOT_HIS = "hearing.room.turn.unnamed"
private const val ALONE = "hearing.bench.alone"
private const val VOICE = "hearing.bench.voice"
private const val PAPER = "hearing.bench.paper"
private const val HAND = "hearing.bench.hand"
internal const val FULL = "hearing.bench.full"
