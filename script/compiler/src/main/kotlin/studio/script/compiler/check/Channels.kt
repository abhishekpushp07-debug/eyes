package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Target
import studio.script.model.story.ChannelWords

/** One message, two ways: finds the words of a question about the way, and refuses one that asks for something else. */
internal object Channels : SeasonCheck, TableMaker {
    const val TOOL = "channel"

    override fun check(input: SeasonInput): List<Problem> =
        input.episodes.flatMap { ChannelReading(input, it).read().problemsOrEmpty() }

    override fun make(
        input: SeasonInput,
        into: MadeTables,
    ) {
        for ((episode, all) in questions(input).groupBy { it.episode }) {
            val words = all.associate { it.interaction to it.sent.first().words }
            into.put(episode, ChannelWords.TABLE, ChannelWords(words))
        }
    }

    /** Every question about the way that has no fault, in the order of the story. */
    fun questions(input: SeasonInput): List<ChannelQuestion> =
        input.episodes
            .sortedBy { it.pack.header.episode }
            .flatMap { ChannelReading(input, it).read().getOrNull().orEmpty() }
}

/** A question about the way, and the one message on each way that is written. */
internal class ChannelQuestion(
    val episode: Int,
    val interaction: Int,
    val pc: Int,
    val ref: SourceRef,
    val sent: List<Sent>,
) {
    /** [at] counts from the first op of the episode. */
    class Sent(
        val thread: ThreadId,
        val words: String,
        val at: Moment,
        val ref: SourceRef,
    )
}

/** The way an option takes. Null for one that is only words on a card. */
internal fun InteractionDef.way(option: Int): Target? =
    options[option].targets.firstOrNull { it is Target.Thread || it is ContactTarget }
