package studio.engine.sitting

import studio.engine.query.routeAnswer
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.vm.matchingOption
import studio.engine.vm.selection
import studio.kernel.ContactId
import studio.script.model.ir.Presentation
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.Sitting

/** What becomes of a paper he lays before the bench. Only what was [Sent] is in the journal. */
public sealed interface Tender {
    public data object Sent : Tender

    public data class Refused(
        val verdict: ChainVerdict,
    ) : Tender

    public data class OutOfTurn(
        val floor: ContactId,
    ) : Tender

    /** It answers nothing, and the bench says "Go on". The screen counts these as on the cross board. */
    public data object Unmoved : Tender

    /** The room had moved on, or he does not hold the thing. Nothing happened, nothing counts, he may press again. */
    public data object Late : Tender
}

/**
 * Lays [items] down against one [line] of the record, or against the last thing the other side said: laying a paper down
 * means now. Whether a line matters is found out here and only for the line he chose, so no screen can know it before him.
 */
public fun SittingReader.tender(
    frame: SessionState,
    items: List<Target>,
    line: Int? = null,
    send: (Input.Submit) -> Unit,
): Tender {
    val reading = read(frame)?.takeIf { session.state.value === frame }
    if (reading == null || items.isEmpty() || !items.all(reading.names::holds)) return Tender.Late
    reading.interrupted()?.let { return Tender.OutOfTurn(it) }
    val verdict = reading.verdict(items)
    if (verdict != ChainVerdict.Stands) return Tender.Refused(verdict)
    val answer = reading.answer(items, line) ?: return Tender.Unmoved
    val heard = session.routeAnswer(frame, answer, miss = { }, send = send)
    return if (heard) Tender.Sent else Tender.Late
}

/** Whose turn he would break into. When the story stands still and waits for his answer, it is his whatever the table says. */
private fun SittingReading.interrupted(): ContactId? {
    val move = view.move
    val his =
        move != null && (move.kind == Sitting.MoveKind.OBJECTION || frame.view.raw.pending.interaction == move.ask)
    return view.floor?.takeUnless { his || it == frame.view.raw.player }
}

/** One voice speaking twice is never two proofs, whatever was asked for. */
private fun SittingReading.verdict(items: List<Target>): ChainVerdict {
    val voices = Voices(frame, sitting.voices)
    val spoken = items.flatMap(voices::each)
    val verdict = ChainVerdict.of(spoken, view.move?.voices ?: ONE_VOICE)
    if (verdict !is ChainVerdict.SameVoice) return verdict
    val voice = spoken[verdict.second]
    return verdict.copy(voice = voices.label(voice) ?: names.file(voice))
}

/** The answer he gives with it, or null when it answers nothing that is open, or only what he has tried before. */
private fun SittingReading.answer(
    items: List<Target>,
    line: Int?,
): Input.Submit? {
    val ask = view.move?.ask?.takeIf { frame.interaction?.present == Presentation.TOOL } ?: return null
    val said = view.record.lines
    val against = if (line == null) said.lastOrNull(sitting::opposes) else said.getOrNull(line)
    val thing = items.singleOrNull() ?: SetOf(items.toSet())
    val claims = book.pack.claims(ask)
    val answers =
        if (claims.isEmpty()) {
            listOf(thing)
        } else {
            claims
                .filterValues {
                    against?.holds(it) == true
                }.keys
                .map { Target.Against(it, thing) }
        }
    val world = frame.view.raw
    val question = book.pack.interactions[ask]
    val tried = world.pending.attempt(ask).tried
    return answers
        .firstOrNull { answer -> world.selection(answer)?.let(question::matchingOption)?.let { it !in tried } == true }
        ?.let { Input.Submit(ask, it) }
}

private const val ONE_VOICE = 1
