import org.junit.Assert.assertEquals
import org.junit.Test

class CheckPurityTaskTest {
    private val path = "engine/src/main/kotlin/Probe.kt"

    @Test
    fun commentMarkersInTemplatesCannotHideClockCalls() {
        val source =
            $$"""
            fun url(h: String) = "https://$h" + System.currentTimeMillis()
            fun prefix(h: String) = "$h/*"
            fun next() = System.nanoTime()
            /* An actual comment ends here. */
            """.trimIndent()
        assertEquals(
            listOf(
                "$path:1: forbidden in deterministic engine: System.currentTimeMillis",
                "$path:3: forbidden in deterministic engine: System.nanoTime",
            ),
            purityViolations(path, source),
        )
    }

    @Test
    fun checksNestedExpressionsAndSkipsCommentsAndLiteralText() {
        val source =
            $$"""
            import java.lang.System as Clock
            val text = "System.nanoTime() \${Thread.sleep(1)} ${run {
                /* outer /* } */ Clock.nanoTime() */
                val brace = '}'
                "https://$brace/${Clock.nanoTime()}" // } System.nanoTime()
            }} /* ${Thread.sleep(1)}"
            """.trimIndent()
        assertEquals(
            listOf(
                "$path:5: forbidden in deterministic engine: Clock.nanoTime",
                "$path:6: forbidden in deterministic engine: Thread.sleep",
            ),
            purityViolations(path, source),
        )
    }

    /** The contract is for every pure module, and a full name needs no import. */
    @Test
    fun aClockOrChanceByItsFullNameIsFoundInAllThatShips() {
        val lines =
            listOf(
                "val a = java.time.Instant.now()",
                "val b = kotlin.random.Random.nextInt()",
                "val c = System.currentTimeMillis()",
                "val d = LocalDate.now(zone)",
                "val e = Clock.systemUTC()",
                "val f = kotlin.time.TimeSource.Monotonic.markNow()",
            )
        val named =
            "Instant.now kotlin.random System.currentTimeMillis LocalDate.now Clock.systemUTC TimeSource.Monotonic"
                .split(' ').withIndex().map { (index, name) -> "${index + 1}: $name" }
        fun names(path: String) =
            purityViolations(path, lines.joinToString("\n")).map {
                it.removePrefix("$path:").replace(" forbidden in deterministic engine:", "")
            }
        for (module in listOf("kernel", "engine", "script/model", "script/compiler", "desk", "panel")) {
            assertEquals(module, named, names("$module/src/main/kotlin/A.kt"))
        }
        for (own in listOf("script/cli/src/main", "sim/src/main", "testkit/src/main", "panel/src/test")) {
            assertEquals(own, emptyList<String>(), names("$own/kotlin/A.kt"))
        }
        assertEquals(listOf("3: System.currentTimeMillis"), names("engine/src/test/kotlin/A.kt"))
        val story = "val now = sessionClock.now()\nval at = StoryClock.now\nval random = Rng(1)"
        assertEquals(emptyList<String>(), purityViolations("engine/src/main/kotlin/A.kt", story))
        val import = "import kotlin.random.Random"
        assertEquals(1, purityViolations("panel/src/main/kotlin/A.kt", import).size)
    }

    @Test
    fun respectsRawAndMultiDollarTemplates() {
        val quotes = "\"\"\""
        val source =
            $$$"""
            val raw = $$$quotes
            $h/* System.nanoTime()
            ${java.util.Date()}
            $$$quotes
            val other = $$"${System.nanoTime()} // $${Thread.sleep(1)}"
            """.trimIndent()
        assertEquals(
            listOf(
                "$path:3: forbidden in deterministic engine: java.util.Date",
                "$path:5: forbidden in deterministic engine: Thread.sleep",
            ),
            purityViolations(path, source),
        )
    }
}
