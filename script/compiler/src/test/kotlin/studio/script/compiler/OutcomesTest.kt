package studio.script.compiler

import studio.kernel.ContactId
import studio.script.compiler.lower.Lowering
import studio.script.compiler.lower.Outcomes
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.compiler.sem.Segment
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class OutcomesTest {
    @Test
    fun unattributedQuotesRemainNarrationEvenWithAPlayerLine() {
        val parts = listOf(Segment("say.cont", "One"), Segment("say.led", "Two", lead = "A minute later"))
        val result = Outcomes().lower(parts, ContactId("me"), "My line")
        assertEquals(listOf("\"One\""), assertIs<Op.Narrate>(result[1]).beats)
        assertEquals(listOf("A minute later: \"Two\""), assertIs<Op.Narrate>(result.last()).beats)
    }

    @Test
    @Suppress("MagicNumber")
    fun putsTheQuotedPlayerBubbleFirstAndKeepsEveryOutcomeExecutable() {
        val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/tareekh")).getOrNull())
        val tree = SeasonAssembler.assemble(source, source.manifest.seasons.single())
        val options =
            tree.episodes.flatMap { episode ->
                val result = Lowering.lower(source, tree, episode)
                assertNotNull(
                    result.getOrNull(),
                    result.problemsOrEmpty().toString(),
                ).pack.interactions.flatMap { it.options }
            }
        for (option in options) {
            assertTrue(
                option.outcome.all {
                    it is Op.Say || it is Op.Narrate || it is Op.Sys ||
                        it is Op.Hold
                },
            )
        }
        val quoted = options.single { it.label.startsWith("Pehle poochho:") }
        assertEquals(3, quoted.outcome.size)
        val player = assertIs<Op.Say>(quoted.outcome.first())
        assertEquals(Body.Text(authorExcerpt("e1:134:23:90")), player.body)
        assertIs<Op.Say>(quoted.outcome[1])
        assertIs<Op.Narrate>(quoted.outcome.last())
    }
}
