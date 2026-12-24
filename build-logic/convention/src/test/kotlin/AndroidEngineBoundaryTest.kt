import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidEngineBoundaryTest {
    @Test
    fun mountedScreensMaySendInputButCannotReplayUnrevealedContent() {
        for (module in listOf("apps/chat", "ui/phone")) {
            val name = "import studio.engine.vm.Vm"
            val path = "$module/src/main/kotlin/Screen.kt"
            assertTrue(androidEngineViolations(path, "import studio.engine.vm.Input").isEmpty())
            assertEquals(1, androidEngineViolations(path, name).size)
            assertTrue(androidEngineViolations("$module/src/test/kotlin/Replay.kt", name).isEmpty())
        }
    }

    @Test
    fun theConversationDigestIsConfinedToTheOracle() {
        val digest = "import studio.engine.vm.WorldHash"
        assertTrue(androidEngineViolations("apps/chat/src/test/kotlin/Plan.kt", digest).isEmpty())
        assertTrue(androidEngineViolations("apps/chat/src/main/kotlin/Plan.kt", digest).isNotEmpty())
    }

    @Test
    fun debugReplayDoesNotLeakIntoShippingCode() {
        val code = "import studio.engine.vm.Vm as Machine"
        assertTrue(androidEngineViolations("app/src/debug/kotlin/Probe.kt", code).isEmpty())
        assertEquals(1, androidEngineViolations("app/src/main/kotlin/Probe.kt", code).size)
        assertEquals(1, androidEngineViolations("ui/kit/src/debug/kotlin/View.kt", code).size)
    }

    @Test
    fun flagsWildcardsAliasesAndQualifiedNamesButIgnoresCommentsAndStrings() {
        val code =
            """
            import studio.engine.world.*
            import studio.engine.vm.Input as Pick
            import studio.engine.world.EpisodeKey
            // studio.engine.vm.Vm
            val note = "studio.engine.world.World"
            val raw = studio . engine . `world` . World()
            """.trimIndent()
        val problems = androidEngineViolations("platform/src/main/kotlin/Use.kt", code)
        assertEquals(listOf("world.*", "vm.Input", "world.World"), problems.map { it.substringAfter("studio.engine.") })
    }
}
