package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.ContextResolver
import studio.script.compiler.resolve.MediaTags
import studio.script.compiler.resolve.NoteBinder
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class NoteBinderTest {
    @Test
    fun bindsTheNineGoldenArtBriefsInContext() {
        val fixture = AstFixture.load()
        val rows =
            fixture.episodes.flatMap { episode ->
                val contexts = ContextResolver.resolve(episode, fixture.source.manifest, fixture.source.cast).value
                val byRef = episode.items.associateBy { it.ref }
                val result = NoteBinder.bind(episode, contexts, MediaTags.extract(episode).value)
                assertEquals(emptyList(), result.warnings)
                result.value.art.map { brief ->
                    val target = byRef.getValue(brief.target)
                    val subject =
                        if (target is Item.Pin) {
                            "pin" to target.id.value
                        } else {
                            "msg" to
                                assertIs<Item.Message>(target).who
                        }
                    listOf(
                        episode.number,
                        brief.ref.line,
                        subject.first,
                        subject.second,
                        brief.target.line,
                    ).joinToString("\t")
                }
            }
        val expected =
            Files
                .readAllLines(
                    Fixtures.repoRoot().resolve("titles/_fixtures/golden/tareekh/art.tsv"),
                ).drop(1)
        assertEquals(expected, rows)
    }

    @Test
    fun skipsOtherNotesAndRequiresTheSameContext() {
        val episode =
            assertNotNull(
                AstFixture
                    .parse(
                        """
                        = EP 1 | Practice | 1 Jan 2028 | Short practice
                        09:00 ME: [photo]
                        # Keep this note
                        # ART: First drawing
                        * First event
                        @ Another
                        # ART: Second drawing
                        # Trailing note
                        """.trimIndent(),
                    ).getOrNull(),
            )
        val another = Context.InThread(assertNotNull(ThreadId.of("another").getOrNull()))
        val switch =
            episode.items
                .filterIsInstance<Item.ThreadSwitch>()
                .single()
                .ref.line
        val contexts = episode.items.associate { it.ref to if (it.ref.line >= switch) another else Context.InScene }
        val result = NoteBinder.bind(episode, contexts, MediaTags.extract(episode).value)

        val art = result.value.art.single()
        assertEquals("First drawing", art.text)
        assertEquals(
            episode.items
                .filterIsInstance<Item.Message>()
                .single()
                .ref,
            art.target,
        )
        assertEquals(ProblemCode.SEMANTIC_ART_UNBOUND, result.warnings.single().code)
        assertEquals(
            episode.items
                .filterIsInstance<Item.Event>()
                .single()
                .ref,
            result.value.notes
                .first()
                .target,
        )
        assertNull(
            result.value.notes
                .last()
                .target,
        )
    }
}
