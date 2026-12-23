package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.lex.Lexer
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.ContextResolver
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class ContextResolverTest {
    @Test
    fun mainStoryResolvesSceneLedgerAndBranchInheritance() {
        val fixture = AstFixture.load()
        val source = fixture.source
        val ledger = source.manifest.apps.single { it.kind == "ledger" }
        val resolved =
            fixture.episodes.associate { episode ->
                val checked = ContextResolver.resolve(episode, source.manifest, source.cast)
                assertTrue(checked.warnings.isEmpty(), checked.warnings.toString())
                episode.number to checked.value
            }
        val intro = resolved.getValue(FOUR).filterKeys { it.line < FIRST_THREAD }
        assertEquals(SCENE_SIZE, intro.size)
        assertTrue(intro.values.all { it == Context.InScene })
        assertEquals(
            Context.InApp(ledger.id),
            resolved
                .getValue(THREE)
                .entries
                .single { it.key.line == CHOICE }
                .value,
        )
        val scene = resolved.getValue(FIVE).entries.single { it.key.line == TRANSITION_MESSAGE }
        assertEquals(Context.InScene, scene.value)
        val raw = Fixtures.read("titles/tareekh/${scene.key.file}")
        val parsed = assertNotNull(EpisodeParser.parse(Lexer.lines(raw), scene.key.file).getOrNull())
        assertNotNull(parsed.items.single { it.line == TRANSITION_MESSAGE }.thread)
    }

    @Test
    fun warnsOnlyOnPlayableItemsInheritingAClosedBranchThread() {
        val source = AstFixture.load("titles/_fixtures/mini").source
        val text =
            """
            = EP 1 | One | 1 Jan 2028 | Test
            % IF X | First
            @ Nell
            % END
            * Notice
            ! Lock
            10:00 ME: Hi
            + P01 | Key | Receipt
            ? Reply
            - [ok] Test
            @ Files
            * Loans · your day page
            """.trimIndent()
        val ast = assertNotNull(AstFixture.parse(text).getOrNull())
        val checked = ContextResolver.resolve(ast, source.manifest, source.cast)
        assertEquals(THREE, checked.warnings.size)
        assertTrue(checked.warnings.all { it.code == ProblemCode.SEMANTIC_CONTEXT_LEAK })
        val message = ast.items.filterIsInstance<Item.Message>().single()
        assertEquals(Context.InThread(ThreadId("nell")), checked.value[message.ref])
        val app = source.manifest.apps.single { it.kind == "ledger" }
        assertEquals(Context.InApp(app.id), checked.value[ast.items.last().ref])
    }

    private companion object {
        const val THREE = 3
        const val FOUR = 4
        const val FIVE = 5
        const val FIRST_THREAD = 37
        const val SCENE_SIZE = 21
        const val CHOICE = 172
        const val TRANSITION_MESSAGE = 143
    }
}
