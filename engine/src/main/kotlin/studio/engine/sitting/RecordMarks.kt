package studio.engine.sitting

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.paper.WrittenPaper
import studio.engine.session.SessionState
import studio.engine.vm.choiceDirection
import studio.engine.vm.declared
import studio.engine.world.Answered
import studio.engine.world.AttemptState
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.Sitting.MoveKind
import studio.script.model.story.Sitting.Side

/**
 * What was done, among what was said. A mark falls as soon as everything before the answer has been seen: first the stamp,
 * then the room. What the answer brought about, a struck line or a paper of the other side, waits until it has been heard.
 */
internal class RecordMarks(
    private val frame: SessionState,
    private val pack: EpisodePack,
    private val entry: BookedSitting,
    private val names: PaperNames,
    private val words: Lexicon,
) {
    private val sitting = entry.sitting
    private val player = frame.view.raw.player
    private val voices = frame.voices(sitting)

    /** The voices of the other side. The bench is nobody's side. */
    private val others =
        sitting.seats
            .filter { it.side == Side.THEIRS || it.side == Side.WITNESS }
            .map { voices.speaker(OpContext.InScene, it.who) }
    private val numbered = LinkedHashMap<Target, SittingView.Exhibit>()

    /** In the order of tendering. */
    val exhibits: Collection<SittingView.Exhibit> get() = numbered.values

    fun write(
        record: MutableList<RecordLine>,
        proceedings: Proceedings,
    ) {
        val acts = entry.moves.flatMap { acts(it) + listOfNotNull(silence(it, proceedings)) }.sortedBy { it.answer.seq }
        for (act in acts.takeWhile { it.answer.seq <= frame.view.revealed.inc() }) {
            record.enter(act)
            val after = if (act.option == null) null else proceedings.after(act.move.ask, act.answer)
            if (after == null) continue
            if (act.answer.option in act.move.strikes) record.strike(act.answer.seq)
            for (reply in act.move.answers) if (reply.option == act.answer.option) record.put(after, theirs(reply))
        }
    }

    /** One answer to one move. There is no [option] when the time ran out and the writer gave the silence none. */
    private class Act(
        val move: PlayedMove,
        val answer: Answered,
        val option: OptionDef?,
        val shown: Target?,
    ) {
        val tenders = move.kind == MoveKind.EXHIBIT || move.kind == MoveKind.CHAIN
    }

    private fun acts(move: PlayedMove): List<Act> {
        val question = pack.interactions[move.ask]
        return frame.answers(move.ask).map { answer ->
            val option = question.options[answer.option]
            // Without a number the option had a single thing. One that is gone from the script is not made up.
            val given = answer.given
            val first = option.targets.firstOrNull()
            val shown = if (given is Target.Pick) frame.view.raw.declared(question, given, answer) else first
            Act(move, answer, option, shown.takeUnless { it is Target.Pick })
        }
    }

    /** Time that ran out without an option of its own leaves no entry. It is found by what came after the question. */
    private fun silence(
        move: PlayedMove,
        proceedings: Proceedings,
    ): Act? {
        val attempt =
            frame.view.raw.pending
                .attempt(move.ask)
        if (attempt.state != AttemptState.TIMED_OUT) return null
        val last = attempt.answers.lastOrNull()?.let { proceedings.after(move.ask, it) }
        val seq = last ?: frame.view.playedAt(move.pc) ?: return null
        return Act(move, Answered(NOWHERE, null, seq, null), null, null)
    }

    /** What he said aloud is already a line of the record. It is marked there and never written twice. */
    private fun MutableList<RecordLine>.enter(act: Act) {
        val aloud = act.move.kind == MoveKind.QUESTION && act.option?.say != null
        val seq = act.answer.seq
        val own = if (aloud) indexOfFirst { it.seq == seq && it.line.by == player } else NOWHERE
        if (own != NOWHERE) {
            set(own, get(own).copy(line = get(own).line.with(mark = "")))
        } else if (!aloud || seq <= frame.view.revealed) {
            put(seq, his(act))
        }
    }

    private fun MutableList<RecordLine>.put(
        seq: Int,
        line: WrittenPaper.Line,
    ) {
        val place = indexOfFirst { it.seq > seq || (it.seq == seq && it.line.mark == null) }
        add(if (place == NOWHERE) size else place, RecordLine(seq, line))
    }

    /** Something the other side has said. */
    fun opposes(entry: RecordLine): Boolean = entry.line.mark == null && entry.voice in others

    private fun MutableList<RecordLine>.strike(before: Int) {
        val place = indexOfLast { it.seq < before && opposes(it) }
        if (place != NOWHERE) set(place, get(place).copy(line = get(place).line.with(struck = true)))
    }

    private fun List<RecordLine>.his(act: Act): WrittenPaper.Line {
        val papers = if (act.tenders) act.shown?.papers().orEmpty() else emptyList()
        val text = if (papers.isEmpty()) act.done() else tendered(papers, putTo(act))
        return WrittenPaper.Line(
            text,
            player,
            act.answer.clock,
            mark = papers.joinToString(" + ") { number(it, player) },
        )
    }

    private fun Act.done(): String =
        when {
            move.kind == MoveKind.OBJECTION -> words.text(if (letPass()) RecordWords.PASSED else RecordWords.OBJECTION)
            option == null -> words.text(RecordWords.SILENCE)
            move.kind == MoveKind.PLEA && shown != null -> names.of(shown)
            else -> option.say ?: option.label
        }

    /** The breath ended, or he let it pass himself: both are the same silence. */
    private fun Act.letPass(): Boolean {
        val pass = (pack.choiceDirection(move.ask)?.get("onTimeout") as? JsonPrimitive)?.intOrNull
        return option == null || answer.option == pass
    }

    private fun theirs(reply: PlayedMove.Reply): WrittenPaper.Line {
        val number = voices.number(OpContext.InScene, reply.by)
        val by = reply.by.takeIf { number == null }
        return WrittenPaper.Line(names.of(reply.item), by, mark = number(reply.item, reply.by), called = number)
    }

    private fun tendered(
        papers: List<Target>,
        line: String?,
    ): String {
        val all = papers.joinToString("; ", transform = names::of)
        return if (line == null) all else words.text(RecordWords.PUT, "papers" to all, "line" to line)
    }

    /** The line that holds the claim, else the last thing the other side had said. A claim from elsewhere is not in the record. */
    private fun List<RecordLine>.putTo(act: Act): String? {
        val quote = (act.shown as? Target.Against)?.let { pack.claims(act.move.ask)[it.claim] }
        return lastOrNull { entry ->
            entry.seq < act.answer.seq && if (quote == null) opposes(entry) else entry.line.holds(quote)
        }?.line?.text
    }

    /** The first time a paper is laid down it gets a number of its side, and keeps it whoever shows it again. */
    private fun number(
        item: Target,
        by: ContactId,
    ): String {
        val paper = names.paper(item)
        return numbered
            .getOrPut(paper) {
                val side =
                    sitting.seats
                        .firstOrNull { it.who == by }
                        ?.mark
                        .orEmpty()
                val count = numbered.values.count { it.mark.dropLastWhile(Char::isDigit) == side }.inc()
                SittingView.Exhibit(side + count, by, paper, names.of(paper))
            }.mark
    }

    private companion object {
        const val NOWHERE = -1
    }
}

/** The papers of one tender. Where any two of several would do and nobody knows which he took, the first ones stand for them. */
internal fun Target.papers(): List<Target> =
    when (this) {
        is Target.Against -> target.papers()
        is Target.Sequence -> items
        is SetOf -> items.take(enough)
        else -> listOf(this)
    }
