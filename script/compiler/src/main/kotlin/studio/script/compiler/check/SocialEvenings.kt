package studio.script.compiler.check

import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.story.Account
import studio.script.model.story.SocialTable
import studio.script.model.story.Tally

/**
 * A number or a watcher of tomorrow would tell this evening what is to come. So an episode packs its feed only up to the last minute
 * that was reached, and a later one packs the same row again once there is more to it: the feed takes the last row of a line.
 */
internal object SocialEvenings : TableMaker {
    override fun make(
        input: SeasonInput,
        into: MadeTables,
    ) {
        val episodes = input.episodes.sortedBy { it.pack.header.episode }
        val written = episodes.map { it.tables.of(SocialTable.TABLE)?.value ?: SocialTable() }
        // An evening that is told later may lie earlier. What was reached once stays reached.
        val reached = episodes.map { it.pack.lastMinute() }.runningReduce(::maxOf)
        for ((index, episode) in episodes.withIndex()) {
            val evening = Evening(reached.getOrNull(index.dec()), reached[index])
            val table = evening.table(written.take(index), written[index])
            if (table != SocialTable()) into.put(episode.pack.header.episode, SocialTable.TABLE, table)
        }
    }

    private fun EpisodePack.lastMinute(): StoryInstant =
        ops.mapNotNull { it.clock }.maxOrNull() ?: StoryInstant(header.date, StoryClock(MIDNIGHT))

    private const val MIDNIGHT = 0
}

/** What comes to light after [before] and until [now]. */
private class Evening(
    private val before: StoryInstant?,
    private val now: StoryInstant,
) {
    fun table(
        earlier: List<SocialTable>,
        own: SocialTable,
    ): SocialTable {
        val posts = earlier.flatMap { it.post }.filter { late(it.likes.map(Tally::at)) } + own.post
        val stories = earlier.flatMap { it.story }.filter { row -> late(row.watchers.map { it.at }) } + own.story
        return own.copy(
            post = posts.map { it.copy(likes = it.likes.shown()) },
            story = stories.map { row -> row.copy(watchers = row.watchers.filter { it.at <= now }) },
            account = accounts(earlier.flatMap { it.account }, own.account),
        )
    }

    /** All rows of one person count together, so one that comes again brings all his numbers and the words of the last. */
    private fun accounts(
        earlier: List<Account>,
        own: List<Account>,
    ): List<Account> {
        val again = earlier.filter { late(it.followers.map(Tally::at)) }.map { it.who }.toSet()
        val people = (own.map { it.who } + again).distinct()
        return people.map { who ->
            val rows = (earlier + own).filter { it.who == who }
            val counted = if (who in again) rows else rows.takeLast(ONE)
            rows.last().copy(followers = counted.flatMap { it.followers }.sortedBy { it.at }.shown())
        }
    }

    private fun late(minutes: List<StoryInstant>) = before != null && minutes.any { it > before && it <= now }

    private fun List<Tally>.shown() = filter { it.at <= now }

    private companion object {
        const val ONE = 1
    }
}
