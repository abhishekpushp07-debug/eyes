package studio.script.compiler

import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.story.SocialTable
import studio.script.model.story.Tally
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** What the pack of an evening may know about the next morning: nothing. */
@Suppress("MagicNumber")
internal class SocialEveningsTest {
    private fun packed(vararg evenings: Evening): List<SocialTable?> {
        val title = FeedTitle(*evenings)
        assertEquals(emptyList(), title.faults)
        return title.season.episodes.map { SocialTable.TABLE.of(it.pack) }
    }

    /** What the writer wrote, in the form of a pack. */
    private fun LoweredEpisode.written() = tables.of(SocialTable.TABLE)?.value

    private fun tally(
        day: Int,
        clock: String,
        count: Int,
    ) = "{ at = \"$day Mar 2031, $clock\", count = $count }"

    private fun followers(vararg tallies: String) = "followers = [${tallies.joinToString()}]"

    private val likes = "likes = [${tally(7, "21.40", 3)}, ${tally(8, "07.10", 12)}, ${tally(9, "08.00", 40)}]"
    private val post = "[[post]]\nid = \"train\"\nat = 'message(page, \"Last train\")'\n$likes\n"
    private val watchers =
        "watchers = [{ who = \"bruno\", at = \"7 Mar 2031, 22.06\" }, { who = \"orla\", at = \"8 Mar 2031, 07.20\" }]"
    private val story = "[[story]]\nid = \"bus\"\nat = 'message(page, \"On the night bus\")'\n$watchers\n"
    private val rows = Evening(NIGHT, post + story)

    @Test
    fun theFirstEveningKnowsNoWatcherAndNoNumberOfTheNextMorning() {
        val title = FeedTitle(rows, Evening(MORNING))
        assertEquals(emptyList(), title.faults)
        val (night, morning) = title.season.episodes
        val first = night.pack.tables.toString()
        assertFalse("orla" in first || "\"count\":12" in first, first)
        val before = checkNotNull(SocialTable.TABLE.of(night.pack))
        assertEquals(listOf(3L) to listOf("bruno"), before.numbers() to before.watchers())
        val after = checkNotNull(SocialTable.TABLE.of(morning.pack))
        assertEquals(listOf(3L, 12L) to listOf("bruno", "orla"), after.numbers() to after.watchers())
        assertEquals(before.post.single().at, after.post.single().at, "It is still the line of the first evening")
    }

    @Test
    fun aRowComesAgainOnlyWhenThereIsMoreToIt() {
        val (_, morning, noon) = packed(rows, Evening(MORNING), Evening("@ Bruno\n08:30 Bruno: Hello?"))
        assertEquals(1 to 1, morning?.run { post.size to story.size })
        assertEquals(1 to 0, noon?.run { post.size to story.size })
        assertEquals(listOf(3L, 12L, 40L), noon?.numbers())
    }

    @Test
    fun theLastMinuteReachedIsTheLastClockOfAnyEveningSoFar() {
        val label = packed(rows, Evening("$MORNING\n10 Mar 2031 Bruno: Old.")).last()
        assertEquals(listOf(3L, 12L), label?.numbers(), "A date over an old message is no clock")
        val end = packed(Evening(NIGHT, post.replace("8 Mar 2031, 07.10", "7 Mar 2031, 22.30"))).single()
        assertEquals(listOf(3L, 12L), end?.numbers(), "What is there in the last minute is seen")
        val back =
            packed(rows, Evening(MORNING), Evening("@ Bruno\n20:00 Bruno: Hello?", day = 7), Evening(MORNING, day = 8))
        assertEquals(listOf(null, null), back.takeLast(2), "Whoever goes back in time has seen the morning already")
    }

    @Test
    fun withoutLaterNumbersEveryPackHoldsWhatWasWritten() {
        val early = Evening(NIGHT, (post + story).replace(Regex(""", \{[^}]*"[89] Mar[^}]*}"""), ""))
        val own = "[[account]]\nwho = \"ines\"\nabout = \"New words\"\n${followers(tally(8, "07.05", 9))}\n"
        for (title in listOf(FeedTitle(early), FeedTitle(early, Evening(MORNING, own)))) {
            assertEquals(emptyList(), title.faults)
            for (episode in title.season.episodes) {
                assertEquals(episode.written(), SocialTable.TABLE.of(episode.pack))
            }
        }
        assertEquals(
            emptySet(),
            FeedTitle(Evening(NIGHT))
                .season.episodes
                .single()
                .pack.tables.keys,
        )
    }

    @Test
    fun thePageOfAPersonKeepsItsLastWordsAndCountsForward() {
        fun account(
            about: String,
            followers: String,
        ) = "[[account]]\nwho = \"ines\"\nabout = \"$about\"\n$followers\n"
        val first = account("Old words", followers(tally(7, "21.00", 100), tally(9, "08.00", 300)))
        val second = account("New words", followers(tally(8, "07.00", 200)))
        val third = Evening("@ Bruno\n08:30 Bruno: Hello?")
        val tables = packed(Evening(NIGHT, first), Evening(MORNING, second), third)
        assertEquals(
            listOf("Old words" to listOf(100L), "New words" to listOf(200L), "New words" to listOf(100L, 200L, 300L)),
            tables.map { checkNotNull(it).account.single() }.map { it.about to it.followers.map(Tally::count) },
        )
    }

    private fun SocialTable.numbers() = post.single().likes.map { it.count }

    private fun SocialTable.watchers() = story.single().watchers.map { it.who.value }

    private companion object {
        const val NIGHT = """
            @ Noticeboard · Ines
            21:40 Ines: Last train.
            22:05 Ines: On the night bus.
            22:30 Bruno: Wait.
        """
        const val MORNING = "@ Noticeboard · Ines\n07:30 Bruno: Good morning."
    }
}
