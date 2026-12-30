package studio.script.compiler

import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.BranchMap
import studio.script.compiler.report.BranchPage
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

/** With `-Dstudio.pages=<folder>` the pages are also written there, to be looked at. */
@Suppress("MagicNumber")
internal class BranchPageTest {
    @Test
    fun everyRoadOfMiniAndBigStandsOnItsPageOnceWithoutASentenceOfTheStory() {
        for (title in listOf("mini", "big")) {
            val episodes = episodes(title)
            val page = BranchPage(episodes).html("$title <one>")
            keep(title, BranchPage(episodes, words = true).html(title))

            val forks =
                BranchMap
                    .of(episodes)
                    .roads
                    .filterNot { it.taken }
                    .map { "e${it.at.episode}-${it.at.pc}" }
            val shown = Regex(" id=\"([^\"]+)\"").findAll(page).map { it.groupValues[1] }.toList()
            assertEquals(forks.sorted(), shown.sorted(), title)
            for (tag in listOf("details", "section", "div", "ul", "li", "p", "button")) {
                assertEquals(count(page, "<$tag[ >]"), count(page, "</$tag>"), "$title <$tag>")
            }
            assertContains(page, "$title &lt;one&gt;")
            assertFalse(
                Regex("https?://|<link|src=|@import|url\\(").containsMatchIn(page),
                "it opens without a network",
            )
            assertEquals(emptyList(), sentences(episodes).filter { it.length > 12 && it in page }, title)
        }
    }

    @Test
    fun theWordsStandOnThePageWhenTheWriterAsksForThem() {
        val episodes = episodes("mini")
        val page = BranchPage(episodes, words = true).html("Mini")
        assertContains(
            page,
            episodes
                .first()
                .pack.header.name,
        )
        assertContains(
            page,
            episodes
                .first()
                .pack.interactions
                .first()
                .prompt,
        )
    }

    private fun episodes(title: String): List<LoweredEpisode> {
        val root = Fixtures.repoRoot().resolve("titles/_fixtures/$title")
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        return source.manifest.seasons.flatMap { checkSeason(source, it).episodes }
    }

    private fun sentences(episodes: List<LoweredEpisode>): List<String> =
        episodes.flatMap { episode ->
            val said = episode.pack.ops.mapNotNull { ((it as? Op.Say)?.body as? Body.Text)?.text }
            val asked = episode.pack.interactions.flatMap { asks -> asks.options.map { it.label } + asks.prompt }
            said + asked + episode.pack.header.name
        }

    private fun count(
        page: String,
        pattern: String,
    ) = Regex(pattern).findAll(page).count()

    private fun keep(
        title: String,
        page: String,
    ) {
        System.getProperty("studio.pages")?.let { Path.of(it, "$title.html").writeText(page) }
    }
}
