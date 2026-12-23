package studio.apps.chat

import studio.apps.chat.media.BodyRenderer
import studio.apps.chat.media.BodyRenderers
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class BodyRenderersTest {
    private val fallback = renderer("attachment")

    @Test
    fun builtInsAndExtensionsUseTheSameEntryForDrawingAndMeasurement() {
        val custom = renderer("custom")
        val registry =
            checkNotNull(
                BodyRenderers.build(fallback, ::renderer, listOf("custom" to custom)).getOrNull(),
            )
        val kinds = listOf("text", "photo", "album", "voice", "forward", "doc", "location", "ride", "loop", "custom")
        for (kind in kinds) {
            assertEquals(kind, registry[kind].render())
            assertEquals(kind.length, registry[kind].reserve())
        }
        assertSame(fallback, registry["future"])
        assertEquals("attachment".length, registry["future"].reserve())
    }

    @Test
    fun duplicateKindReturnsTheKernelDiagnosticAndNoPartialRegistry() {
        val outcome = BodyRenderers.build(fallback, ::renderer, listOf("voice" to renderer("other")))
        val problem = assertIs<Outcome.Err>(outcome).problems.single()
        assertEquals(ProblemCode.BIND_DUPLICATE_KEY, problem.code)
        assertTrue("voice" in problem.message)
    }

    private fun renderer(kind: String): BodyRenderer<() -> String, () -> Int> = BodyRenderer({ kind }, { kind.length })
}
