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
