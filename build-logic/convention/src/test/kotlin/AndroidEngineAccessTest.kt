import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidEngineAccessTest {
    private val production = "app/src/main/kotlin/studio/app/Screen.kt"

    @Test
    fun allowedTypesIncludeTheirVariants() {
        val source =
            """
            import studio.engine.vm.Input as Command
            import studio.engine.world.Item.Bubble
            // studio.engine.vm.Vm
            val text = "studio.engine.world.Carry"
            val event = studio.engine.vm.Emit.ItemAdded
            """.trimIndent()
        assertTrue(forbiddenEngineReferences(production, source).isEmpty())
    }

    @Test
    fun catchesImportsAliasesWildcardsAndQualifiedAccess() {
        val source =
            """
            import studio.engine.vm.Vm as Other
            import studio.engine.world.*
            val test = studio /* gap */ .engine.vm.Step
            import static studio.engine.vm.Replayer.replay;
            import studio.engine.vm.InputOther
            import studio.engine.world.`Carry`
            """.trimIndent()
        val failures = forbiddenEngineReferences(production, source)
        assertEquals(6, failures.size)
        assertTrue(failures.last().startsWith("$production:6:"))
    }

    @Test
    fun debuggerPrivilegesAreLocalToTheNamedSource() {
        val source = "import studio.engine.vm.WorldHash"
        val path = "app/src/debug/kotlin/studio/app/debug/Robot.kt"
        assertTrue(forbiddenEngineReferences(path, source).isEmpty())
        assertEquals(1, forbiddenEngineReferences(path.replace("/debug/", "/main/"), source).size)
        assertEquals(1, forbiddenEngineReferences(path, "import studio.engine.vm.Vm").size)
        assertEquals(1, forbiddenEngineReferences(production, "package studio.engine.world").size)
    }
}
