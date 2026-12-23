package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.script.compiler.resolve.ThreadResolver
import studio.script.model.ThreadKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class ThreadResolverTest {
    @Test
    fun resolvesEachThreadAndRetainsItsEarliestHeading() {
        val (source, episodes) = AstFixture.load().let { it.source to it.episodes }
        val result = ThreadResolver.resolve(episodes.reversed(), source.manifest, source.cast)
        assertTrue(result.problems.isEmpty())
        assertEquals(THREADS, result.threads.size)
        assertEquals(source.cast.threads.associateBy { it.id }, result.threads)
        assertEquals(result.threads.keys, result.first.keys)
        val first = result.first.values.first()
        assertEquals(ONE, first.episode)
        assertEquals(
            episodes
                .first()
                .items
                .first { it.ref == first.ref }
                .ref,
            first.ref,
        )
    }

    @Test
    fun oneDiagnosticForAnUndeclaredThreadWithAStableFirstAppearance() {
        val source = AstFixture.load("titles/_fixtures/mini").source
        val ast = assertNotNull(AstFixture.parse(HEADER + "@ New Person\n@ New Person").getOrNull())
        val result = ThreadResolver.resolve(listOf(ast), source.manifest, source.cast)
        val issue = result.problems.single()
        assertEquals(ProblemCode.SEMANTIC_THREAD_UNDECLARED, issue.code)
        assertEquals(Severity.WARNING, issue.severity)
        val id = ThreadId("new-person")
        assertEquals(ThreadKind.CHAT, result.threads.getValue(id).kind)
        assertTrue(
            result.threads
                .getValue(id)
                .members
                .isEmpty(),
        )
        assertEquals(
            FIRST_HEADING,
            result.first
                .getValue(id)
                .ref.line,
        )
        val strict = ThreadResolver.resolve(listOf(ast), source.manifest, source.cast, strict = true)
        assertEquals(Severity.ERROR, strict.problems.single().severity)
    }

    @Test
    fun disallowsSlugCollisionsWithDeclaredOrNewNames() {
        val source = AstFixture.load("titles/_fixtures/mini").source
        val ast = assertNotNull(AstFixture.parse(HEADER + "@ Nell!\n@ SMS · New\n@ SMS - New").getOrNull())
        val result = ThreadResolver.resolve(listOf(ast), source.manifest, source.cast)
        val collisions = result.problems.filter { it.code == ProblemCode.SEMANTIC_THREAD_COLLISION }
        assertEquals(TWO_COLLISIONS, collisions.size)
        assertEquals(
            ThreadKind.SMS,
            result.threads.values
                .single()
                .kind,
        )
    }

    private companion object {
        const val THREADS = 26
        const val ONE = 1
        const val FIRST_HEADING = 2
        const val TWO_COLLISIONS = 2
        const val HEADER = "= EP 1 | One | 1 Jan 2028 | Test\n"
    }
}
