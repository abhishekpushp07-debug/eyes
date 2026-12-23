package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.lower.Endings
import studio.script.compiler.lower.Lowering
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.compiler.sem.EventKinds
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class EndingsTest {
    @Test
    fun cardsKeepSeriesNumberAndTextAndEachEpisodeHasOneEnding() {
        val source = AstFixture.load().source
        val tree = SeasonAssembler.assemble(source, source.manifest.seasons.single())
        val cards =
            tree.episodes.flatMap { episode ->
                val lower = assertNotNull(Lowering.lower(source, tree, episode).getOrNull())
                val ops = lower.pack.ops
                assertEquals(ONE, ops.filterIsInstance<Op.Lock>().count { it.endsEpisode })
                assertTrue((ops.last() as Op.Lock).endsEpisode)
                ops.filterIsInstance<Op.Sys>().map { it.event }.filter { it.kind == EventKinds.CARD }
            }
        assertEquals((ONE..CARDS).toList(), cards.map { it.fields.getValue("n").toInt() })
        assertTrue(cards.all { it.fields.getValue("text").isNotBlank() })
        assertTrue(
            cards.all {
                it.fields["series"] ==
                    source.manifest.cardSeries
                        .single()
                        .id.value
            },
        )
    }

    @Test
    fun messageAloneCannotEndTheEpisode() {
        val ast = assertNotNull(AstFixture.parse("= EP 1 | Day | 1 Jan 2028 | Go\n09:00 ME: hello").getOrNull())
        val issue = Endings.ending(ast, "fixture.story").single()
        assertEquals(ProblemCode.SEMANTIC_EPISODE_NO_ENDING, issue.code)
    }

    private companion object {
        const val ONE = 1
        const val CARDS = 7
    }
}
