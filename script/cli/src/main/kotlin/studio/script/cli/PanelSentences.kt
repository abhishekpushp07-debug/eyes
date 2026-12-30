package studio.script.cli

import studio.panel.AfterAnswer
import studio.panel.AfterQuestion
import studio.panel.Away
import studio.panel.BrokenHow
import studio.panel.GroupCounts
import studio.panel.LostWhy
import studio.panel.MissKind
import studio.panel.PanelFact
import studio.panel.PanelRecord
import studio.panel.PanelReply

/** What stands beside a line, in words. [option] gives the writer's own text of an answer he listed. */
internal class PanelSentences(
    private val option: (Int) -> String?,
) {
    fun of(counts: GroupCounts<PanelFact>): List<String> =
        counts.answers
            .filter { it != PanelFact.Loss.ANY }
            .sortedBy(::rank)
            .map { "${counts.of(it)} ${of(it)}" }

    /** Losses first, then what went wrong, then how they got past it. */
    private fun rank(fact: PanelFact): Int =
        if (fact is PanelFact.Loss) fact.ordinal else LATER + order.indexOf(fact::class)

    private fun of(fact: PanelFact): String =
        when (fact) {
            is PanelFact.Loss -> lost(fact)
            is PanelFact.Because -> "thought: ${reason(fact.why)}"
            is PanelFact.Missed -> missed(fact.how, fact.option)
            is PanelFact.Solved -> passed(fact.hint)
            is PanelFact.Broke -> broken(fact.how)
            PanelFact.Unsolved -> "tried, no right answer known"
            PanelFact.Finished -> "finished"
            is PanelFact.Said -> "${asked(fact.question)} ${spoken(fact.answer)}"
        }

    private fun lost(how: PanelFact.Loss): String =
        when (how) {
            PanelFact.Loss.ANY -> "lost here"
            PanelFact.Loss.SILENT -> "never came back"
            PanelFact.Loss.LONGER -> "came back days later"
            PanelFact.Loss.DAY -> "came back the next day"
            PanelFact.Loss.SAID_SO -> "said: this lost me"
        }

    /** Everything one player did at one line. Leaving the phone is told only where he was last seen. */
    fun of(
        records: List<PanelRecord>,
        last: Boolean,
    ): List<String> {
        val misses = records.filterIsInstance<PanelRecord.Miss>()
        val wrong = misses.groupBy { missed(it.how, it.option) }.map { (how, all) -> how + times(all.size) }
        val rest = records.mapNotNull { of(it, misses.isNotEmpty()) }
        val away = "was last seen here".takeIf { last && records.last() is PanelRecord.Left }
        return wrong + rest + listOfNotNull(away)
    }

    private fun of(
        record: PanelRecord,
        tried: Boolean,
    ): String? =
        when (record) {
            is PanelRecord.Stop -> stopped(record.away)
            is PanelRecord.Lost -> lost(record.why)
            is PanelRecord.Solved -> passed(record.hint).takeIf { tried || record.hint > NONE }
            is PanelRecord.Answer -> "${asked(record.question)} ${spoken(record.answer)}"
            is PanelRecord.Broken -> broken(record.how)
            is PanelRecord.Finished -> "finished the episode"
            is PanelRecord.Left, is PanelRecord.Miss -> null
        }

    private fun stopped(away: Away) = "stopped, " + if (away == Away.DAY) "back the next day" else "back days later"

    private fun lost(why: LostWhy?) = "said: this lost me" + why?.let { ", ${reason(it)}" }.orEmpty()

    private fun missed(
        how: MissKind,
        listed: Int?,
    ): String =
        when (how) {
            MissKind.OPTION -> "chose " + (listed?.let(option)?.let { "“$it”" } ?: "a wrong answer")
            MissKind.TOOL -> "found the wrong thing"
            MissKind.PROOF -> "showed a proof that does not hold"
            MissKind.TYPED -> "typed something else"
        }

    private fun passed(hint: Int) = if (hint == NONE) "got past it without a hint" else "got past it with hint $hint"

    private fun times(count: Int) = if (count > ONCE) ", $count times" else ""

    private fun reason(why: LostWhy) =
        when (why) {
            LostWhy.WHO -> "who is this?"
            LostWhy.WHAT_TO_DO -> "what do I do?"
            LostWhy.TOO_MUCH -> "too much at once"
            LostWhy.NOT_BELIEVED -> "I do not believe it"
        }

    companion object {
        private const val NONE = 0
        private const val ONCE = 1
        private val LATER = PanelFact.Loss.entries.size
        private val order =
            listOf(
                PanelFact.Broke::class,
                PanelFact.Because::class,
                PanelFact.Missed::class,
                PanelFact.Unsolved::class,
                PanelFact.Solved::class,
            )

        private fun broken(how: BrokenHow) =
            when (how) {
                BrokenHow.FELL -> "had the app fall over here"
                BrokenHow.RESTARTED -> "had to begin the episode again after an update"
                BrokenHow.BACKUP -> "went on from an older copy of the save"
            }

        /** Who reads this answer. Everybody who wrote on that day does, so nothing in it is for one of them alone. */
        fun meant(reply: PanelReply): String {
            val who = reply.broke?.let { broken(it) } ?: reply.wrote?.let { "wrote here on ${it.spoken()}" }
            return "To everybody who ${who ?: "said that this lost him"}"
        }

        fun asked(question: AfterQuestion): String =
            when (question) {
                AfterQuestion.NEXT_TONIGHT -> "the next one tonight?"
                AfterQuestion.HARDEST -> "the hardest thing?"
                AfterQuestion.REMEMBER -> "one thing to remember?"
            }

        fun spoken(answer: AfterAnswer?): String =
            when (answer) {
                null -> "no answer given"
                AfterAnswer.PEOPLE -> "who is who"
                AfterAnswer.TASK -> "what to do"
                AfterAnswer.PACE -> "too much at once"
                AfterAnswer.BELIEF -> "believing it"
                AfterAnswer.WROTE -> "wrote something"
                else -> answer.name.lowercase()
            }
    }
}
