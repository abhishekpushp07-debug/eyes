package studio.script.compiler.book

import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bindSeason
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The practice night asks its two questions on the line. Here they are asked with the answers in another order too. */
internal class PracticeNightAnswerTest {
    private val source =
        assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/_fixtures/p67")).getOrNull())
    private val written = source.manifest.seasons.single()
    private val season = checkSeason(source, written)
    private val lowered = season.episodes.single()
    private val book =
        assertNotNull(
            TimelineBook
                .read(
                    assertNotNull(TomlSource.read(source.book.getValue("timeline")).getOrNull()),
                    source,
                    listOf(bindSeason(source, written, strict = false)),
                    source.fileDeclarations().getOrNull(),
                ).getOrNull(),
        )

    /** By the clock of the gate it is twelve minutes and seven. Both can be marked, and neither is right. */
    @Test
    fun hisSilenceIsThereAndSoAreTheTwoThatTheGateClockShows() {
        val times = listOf("20:24" to "20:43", "20:31" to "20:43", "20:24" to "20:31")
        val silences = times.map { (from, to) -> SpanTarget(minute(from), minute(to), "tarun") }
        assertEquals(emptyList(), asking("For how long", silences))
        val (told) = asking("For how long", silences.reversed())
        assertContains(told, "row(gate, 4) prints 20:31, and by the right clock that was 20:24")
    }

    @Test
    fun hisTwoPapersDisagreeAndHisGoodNightAgreesWithWhatWasSeen() {
        val (loans, gate) = listOf("loans", "gate").map { LogRowTarget(AssetId(it), LAST_OF_HIS) }
        val seen = Target.Pin(PinId("P02"))
        val night = book.facts.map { it.fact.source }.last { it is Target.Message }
        val pairs = listOf(SetOf(setOf(loans, gate)), SetOf(setOf(seen, night)))
        assertEquals(emptyList(), asking("Which two papers", pairs))
        assertContains(asking("Which two papers", pairs.reversed()).single(), "they do not disagree: Tarun is at Hall")
    }

    private fun minute(clock: String) =
        StoryInstant(lowered.pack.header.date, assertNotNull(StoryClock.parse(clock).getOrNull()))

    /** What the check says when the question that begins with [prompt] is asked on the line: the first answer is right. */
    private fun asking(
        prompt: String,
        answers: List<Target>,
    ): List<String> {
        val options =
            answers.mapIndexed { index, answer ->
                val result = if (index == FIRST) ChoiceResult.RIGHT else ChoiceResult.WRONG
                OptionDef("Answer $index", result = result, targets = listOf(answer))
            }
        val questions =
            lowered.pack.interactions.map { def ->
                if (def.prompt.startsWith(prompt)) {
                    InteractionDef(Presentation.TOOL, TIMELINE_TOOL, def.resolve, def.prompt, null, options)
                } else {
                    def
                }
            }
        val pack = with(lowered.pack) { EpisodePack(header, ops, questions, pages, pins, places, assets, direction) }
        val input = SeasonInput(source, season.tree, listOf(lowered.copy(pack = pack)))
        return TimelineAnswerCheck(input, book).check().map { it.message }
    }

    private companion object {
        const val FIRST = 0
        const val LAST_OF_HIS = 4
    }
}
