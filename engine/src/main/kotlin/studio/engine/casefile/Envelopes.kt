package studio.engine.casefile

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.CaseFile
import studio.engine.query.Cases
import studio.engine.session.SessionState
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.story.CaseTable
import studio.script.model.story.StoryEvents

/** An answer that he put away, and the place on his road where the story took it out again. */
internal class Sealed(
    val given: Given,
    val seal: CaseTable.Seal,
    val evening: Chapter,
    val opened: Place?,
)

internal fun Book.sealed(): List<Sealed> =
    chapters.flatMap { evening ->
        evening.answers.mapNotNull { given ->
            given.seal?.let { seal -> Sealed(given, seal, evening, seal.opens.mapNotNull(::reached).minOrNull()) }
        }
    }

/** Closed they carry their day and nothing else. Opened they show his own words, and the papers he laid with them. */
internal fun Book.envelopes(): PersistentList<CaseFile.Envelope> =
    sealed().map { if (it.opened == null) closed(it) else open(it) }.toPersistentList()

/** What lies in one envelope. Only for the moment in which it is in his hands: he knows what he wrote. */
internal fun Book.contents(seal: String): CaseFile.Envelope? = sealed().firstOrNull { it.seal.id == seal }?.let(::open)

private fun Book.closed(envelope: Sealed): CaseFile.Envelope {
    val place = envelope.evening.place(envelope.given.from)
    return CaseFile.Envelope(envelope.seal.id, day(envelope.evening.date(place)), place.at)
}

private fun Book.open(envelope: Sealed): CaseFile.Envelope =
    closed(envelope).copy(said = envelope.given.answer.said, exhibits = numbers(envelope.given))

/** The papers of an answer by their numbers. */
internal fun Book.numbers(given: Given): PersistentList<Int> = given.exhibits.mapNotNull(::number).toPersistentList()

/** The seal that he holds in this frame: the next one to open while the story waits for that, or the one just closed. */
internal fun SessionState.sealAtHand(): String? {
    val question = interaction ?: return justClosed()
    if (question.tool != Cases.ENVELOPE) return justClosed()
    return if (decisionContext == null) null else view.pack?.nextOpening(question.index)
}

/** The row of a seal is never drawn. As long as only such rows follow, his answer is the last thing on the screen. */
private fun SessionState.justClosed(): String? {
    val closed = view.pills(StoryEvents.SEAL_CLOSED).lastOrNull() ?: return null
    val unseen = StoryEvents.silent.sumOf { kind -> view.pills(kind).count { it.seq > closed.seq } }
    return closed.event.seal.takeIf { unseen == view.revealed - closed.seq }
}

private fun EpisodePack.nextOpening(question: Int): String? =
    ops
        .asSequence()
        .dropWhile { (it as? Op.Ask)?.interaction != question }
        .mapNotNull { (it as? Op.Sys)?.event }
        .firstOrNull { it.kind == StoryEvents.SEAL_OPENED }
        ?.seal

private val SysEvent.seal: String? get() = fields["id"]
