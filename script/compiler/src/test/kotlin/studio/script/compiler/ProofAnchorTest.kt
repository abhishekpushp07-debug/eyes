package studio.script.compiler

import studio.kernel.Fold
import studio.kernel.ProblemCode
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.ContextResolver
import studio.script.compiler.sem.Anchor
import studio.script.compiler.sem.Beats
import studio.script.compiler.sem.ProofAnchor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class ProofAnchorTest {
    @Test
    fun checksEveryProofIncludingTheFragmentFoundOnlyInAnOutcome() {
        val fixture = AstFixture.load()
        val source = fixture.source
        val beats = Beats(source.manifest, source.cast, episodes = fixture.episodes)
        val anchors =
            fixture.episodes.flatMap { episode ->
                val contexts = ContextResolver.resolve(episode, source.manifest, source.cast).value
                val result = ProofAnchor.resolve(episode, contexts, beats)
                assertTrue(result.problemsOrEmpty().isEmpty(), result.problemsOrEmpty().toString())
                assertNotNull(result.getOrNull()).values
            }
        val fragments = anchors.filterIsInstance<Anchor.ByText>()
        assertEquals(BY_TEXT, fragments.size)
        assertEquals(BY_LAST, anchors.filterIsInstance<Anchor.LastFromContact>().size)
        val text = Fold.normalize(authorExcerpt("e1:134:116:150"))
        assertTrue(fragments.any { text in it.fragment })
        assertTrue(fixture.items.filterIsInstance<Item.Message>().none { text in Fold.normalize(it.text) })
    }

    @Test
    fun laterAndMutuallyExclusiveMessagesCannotAnchorAProof() {
        val source = AstFixture.load("titles/_fixtures/mini").source
        val text =
            """
            = EP 1 | First | 1 Jan 2028 | Test
            @ Nell
            % IF A | Alternative
            10:00 Nell: First
            % END
            % IF -A | Other
            ? Show
            - [pin P01] Key
            % END
            10:01 Nell: After
            """.trimIndent()
        val episode = assertNotNull(AstFixture.parse(text).getOrNull())
        val contexts = ContextResolver.resolve(episode, source.manifest, source.cast).value
        val result = ProofAnchor.resolve(episode, contexts, Beats(source.manifest, source.cast))
        assertEquals(ProblemCode.SEMANTIC_PROOF_ANCHOR_MISSING, result.problemsOrEmpty().single().code)
    }

    private companion object {
        const val BY_TEXT = 4
        const val BY_LAST = 10
    }
}
