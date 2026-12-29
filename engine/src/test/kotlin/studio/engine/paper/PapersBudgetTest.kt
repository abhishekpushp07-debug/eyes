package studio.engine.paper

import studio.kernel.AssetId
import studio.script.model.ir.EpisodePack
import studio.script.model.story.PAPERS
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperDent
import studio.script.model.story.PaperFeature
import studio.script.model.story.PaperFolds
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperRelief
import studio.script.model.story.PaperSheet
import studio.script.model.story.TornEdge
import studio.script.model.story.TypeHabits
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/** An episode full of paper. Every page of it is taken up for the first time, so its table is read from the pack each time. */
@Suppress("MagicNumber") // Forty invented sheets and a limit.
internal class PapersBudgetTest {
    private val box = PaperBox(0.1, 0.2, 0.3, 0.1)
    private val stills = PaperLight.entries.associateWith { AssetId("lit") }
    private val names = List(40) { "paper-$it" }
    private val desk =
        PaperDesk(
            names.withIndex().associate { (number, name) -> name to sheet(number) },
            pages = names.associateWith { listOf("Paid to ███ today. ".repeat(40)) },
        )

    @Test
    fun aPageOfFortyPapersIsInTheHandAtOnce() {
        val question = arrayOf("form" to "hand", "earlier" to names.first(), "later" to names.last())
        val times =
            List(30) {
                desk.ask(*question) { frame ->
                    val prompt = assertNotNull(frame.interaction)
                    val pack = assertNotNull(frame.view.pack)
                    val fresh = EpisodePack(pack.header, pack.ops, pack.interactions, direction = pack.direction)
                    val mark = TimeSource.Monotonic.markNow()
                    assertEquals(names.size, PAPERS.of(fresh)?.size)
                    val asked = Papers.question(this, frame, prompt)
                    val spent = mark.elapsedNow().inWholeMicroseconds
                    assertEquals(
                        names.last(),
                        asked
                            ?.others
                            ?.single()
                            ?.file
                            ?.value,
                    )
                    spent
                }
            }.sorted()
        System.out.appendLine("P59.24 two of 40 papers: median ${times[15]} us, slowest ${times.last()} us")
        assertTrue(times[15] < 100_000, "median ${times[15]} us")
    }

    private fun sheet(number: Int): PaperSheet =
        PaperSheet(
            features =
                List(
                    6,
                ) { PaperFeature("trait-$it", "Trait $it", "It looks like $number", "$number", listOf(box, box)) },
            machine = TypeHabits(margin = 9 + number % 20),
            relief = PaperRelief(AssetId("dents"), stills, List(4) { PaperDent("dent-$it", "Line $it", box) }),
            torn = TornEdge(TornEdge.Side.BOTTOM, List(48) { 0.02 * sin(it * 0.3 + number) }),
            folds = PaperFolds(listOf(0.5)),
        )
}
