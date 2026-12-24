package studio.script.compiler

import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.ContextResolver
import studio.script.compiler.resolve.SpeakerResolver
import studio.script.compiler.resolve.SpeakerTable
import studio.script.compiler.resolve.ThreadResolver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SpeakerResolverTest {
    @Test
    fun everySpeakerAndOutcomeUsesTheSameAliasRules() {
        val data = AstFixture.load()
        val source = data.source
        val table = resolve(data, strict = true)
        val spoken = data.items.filterIsInstance<Item.Message>()
        assertEquals(TOKENS, spoken.map { it.who }.distinct().size)
        assertEquals(MESSAGES, table.speakers.size)
        assertTrue(table.problems.isEmpty(), table.problems.toString())
        val inspector = assertNotNull(source.cast.resolve("Insp. Meera Kamat"))
        assertEquals(inspector.id, SpeakerResolver.speaker("Meera", source.manifest, source.cast))
        assertEquals(inspector.id, SpeakerResolver.outcomeSpeaker("Meera: Reply", source.manifest, source.cast))
        assertNull(SpeakerResolver.outcomeSpeaker("Narration", source.manifest, source.cast))
    }

    @Test
    fun warnsForOutsidersInSmsAndUnknownNumberThreads() {
        val source = AstFixture.load("titles/_fixtures/mini").source
        for (heading in listOf("SMS · Kit", "+44 001")) {
            val text =
                """
                = EP 1 | One | 1 Jan 2028 | Test
                @ $heading
                09:00 Kit: Hello
                09:01 Nell: Hi
                09:02 ME: Hello
                """.trimIndent()
            val episode = assertNotNull(AstFixture.parse(text).getOrNull())
            val table = resolve(AstFixture(source, listOf(episode)), strict = true)
            val problem = table.problems.single()
            assertEquals(ProblemCode.SEMANTIC_SPEAKER_NOT_IN_THREAD, problem.code)
            assertEquals(Severity.WARNING, problem.severity)
            assertEquals(OUTSIDER_LINE, problem.ref?.line)
        }
    }

    @Test
    fun wrongContactInDirectChatWarnsWhileUnknownSpeakerFollowsStrictMode() {
        val source = AstFixture.load().source
        val text =
            """
            = EP 1 | One | 1 Jan 2028 | Test
            @ Maa
            09:01 Jay: Hi
            09:02 Stranger: Hello
            09:03 ME: Hi
            @ ${source.cast.threads.first { it.written.endsWith("Court Room 6") }.written}
            09:04 Jay: Hello
            """.trimIndent()
        val episode = assertNotNull(AstFixture.parse(text).getOrNull())
        val input = AstFixture(source, listOf(episode))
        val table = resolve(input, strict = false)
        val codes = listOf(ProblemCode.SEMANTIC_SPEAKER_NOT_IN_THREAD, ProblemCode.SEMANTIC_SPEAKER_UNDECLARED)
        assertEquals(codes, table.problems.map { it.code })
        assertTrue(table.problems.all { it.severity == Severity.WARNING })
        assertTrue(ContactId("stranger") in table.speakers.values)
        val strict = resolve(input, strict = true)
        assertEquals(listOf(Severity.WARNING, Severity.ERROR), strict.problems.map { it.severity })
    }

    private fun resolve(
        input: AstFixture,
        strict: Boolean,
    ): SpeakerTable {
        val source = input.source
        val episodes = input.episodes
        val contexts =
            episodes
                .flatMap {
                    ContextResolver
                        .resolve(
                            it,
                            source.manifest,
                            source.cast,
                        ).value
                        .toList()
                }.toMap()
        val threads = ThreadResolver.resolve(episodes, source.manifest, source.cast)
        return SpeakerResolver.resolve(episodes, source.manifest, source.cast, contexts, threads, strict)
    }

    private companion object {
        const val OUTSIDER_LINE = 4
        const val TOKENS = 26
        const val MESSAGES = 474
    }
}
