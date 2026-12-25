import org.gradle.api.GradleException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CheckMountTaskTest {
    @Test
    fun requiresAWholeWordInAnotherMainFileOrWiring() {
        val loose = "game/src/main/kotlin/Loose.kt"
        val sources =
            mapOf(
                loose to "internal fun loose() = loose()\nprivate fun privateHelper() = Unit",
                "game/src/main/kotlin/Root.kt" to
                    "private fun boot() { Bound(); looseSuffix(); résumé() }",
                "game/src/main/kotlin/Bound.kt" to "class Bound",
                "game/src/main/kotlin/Mode.kt" to "internal fun <T> List<T>.résumé() = size",
                "game/src/main/kotlin/Service.kt" to "object Service",
            )

        assertEquals(
            mapOf(loose to listOf("loose")),
            unmountedFiles(sources, sequenceOf("<service name=\"game.Service\" />"), emptySet()),
        )
        val boot = "private fun boot() { Bound(); loose(); résumé() }"
        val mounted = sources + ("game/src/main/kotlin/Root.kt" to boot)
        assertEquals(emptyMap<String, List<String>>(), unmountedFiles(mounted, sequenceOf("game.Service"), emptySet()))
    }

    @Test
    fun ignoresToolFilesAndReasonedExceptions() {
        val allowed = "game/src/main/kotlin/Allowed.kt"
        val annotated = "game/src/main/kotlin/Annotated.kt"
        val sources =
            mapOf(
                allowed to "object Allowed",
                annotated to "@Deprecated(\"old\")\r\npublic object Annotated {\r\n    fun nested() = Unit\r\n}",
                "game/src/main/kotlin/Private.kt" to "private object Private {\n    fun nested() = Unit\n}",
                "testkit/src/main/kotlin/Helper.kt" to "object Helper",
                "ui/testkit/src/main/kotlin/Capture.kt" to "object Capture",
                "benchmark/src/main/kotlin/Bench.kt" to "object Bench",
                "build-logic/convention/src/main/kotlin/Task.kt" to "object BuildTask",
            )

        assertEquals(
            mapOf(annotated to listOf("Annotated")),
            unmountedFiles(sources, emptySequence(), mountExceptions(listOf("", "$allowed Test-only helper."))),
        )
        assertThrows(GradleException::class.java) { mountExceptions(listOf(allowed)) }
    }
}
