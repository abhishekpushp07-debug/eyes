package studio.script.compiler.bind

import kotlinx.serialization.Serializable
import org.junit.Test
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bindSeason
import studio.script.compiler.check.SeasonRules
import studio.script.compiler.checkBoundSeason
import studio.script.compiler.finishSeasons
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@Serializable
internal data class Diary(
    val page: List<Page>,
) {
    @Serializable
    data class Page(
        val at: StoryLine,
        val words: String,
    )
}

/** What one evening knows of a file that the writer wrote for the whole title. */
internal class TablePartTest {
    private val diary = StoryTable("diary", Diary.serializer())
    private val picture = StoryTable("diary", Diary.serializer(), picture = true)
    private val title =
        WrittenTitle().remove(SEALS).remove(THREADS).remove(SUSPECTS).change(THIRD, REST, OWN).write(
            "book/diary.toml",
            """
            [[page]]
            at = "e2 pin(P05)"
            words = "Second evening."
            [[page]]
            at = "e3 pin(P08)"
            words = "Third evening."
            """.trimIndent(),
        )

    @Test
    fun noEpisodeHoldsAWordOfALaterOne() {
        for (table in listOf(diary, picture)) {
            val season = finished(WriterTable(table, part = { all, episode -> all.until(episode.episode) }))
            val held = season.episodes.map { table.of(it.pack)?.page?.map(Diary.Page::words) }
            assertEquals(listOf(null, listOf(SECOND), listOf(SECOND, THIRD_DAY), listOf(SECOND, THIRD_DAY)), held)
            val first =
                season.episodes
                    .first()
                    .pack
                    .toString()
            assertFalse(SECOND in first || THIRD_DAY in first)
        }
    }

    /** The title's pack can be opened on the first evening. */
    @Test
    fun theTitleHoldsNothingThatIsSharedOut() {
        val shared = finished(WriterTable(diary, part = { all, _ -> all }))
        assertEquals(emptyMap(), shared.books.packed + shared.books.pictures)
        assertContains(finished(WriterTable(diary)).books.packed, "diary")
    }

    private fun Diary.until(episode: Int) =
        Diary(page.filter { it.at.episode <= episode }).takeIf { it.page.isNotEmpty() }

    private fun finished(table: WriterTable<Diary>): CheckedSeason {
        val tree =
            bindSeason(
                title.source,
                title.source.manifest.seasons
                    .single(),
                strict = false,
            )
        val seeds = SeedBinding.compileTitle(title.source, listOf(tree))
        val rules = SeasonRules(emptyList(), emptyList())
        return finishSeasons(
            title.source,
            listOf(checkBoundSeason(title.source, tree, seeds)),
            listOf(table),
            rules,
        ).single()
    }

    private companion object {
        const val SECOND = "Second evening."
        const val THIRD_DAY = "Third evening."
    }
}
