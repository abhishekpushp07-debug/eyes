package studio.script.compiler.check

import org.junit.Test
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.SmallTitle
import kotlin.test.assertEquals

/** A pin names the message it was cut from. The compiler says so when the phone could never find that message. */
internal class PinSourceCheckTest {
    @Test
    fun aLineThatStandsThereIsFound() {
        val found =
            listOf(
                """message(tove, 21:00, "The pot is gone")""",
                """message(tove, 21:00, "the POT")""",
                """message(tove, 2 Mar 2031, "The pot")""",
                """message(tove, 20:00, "Good evening")""",
                """message(tove, 21:00, "Then ask")""",
                "scene",
                "info(tove)",
            )
        assertEquals(emptyMap(), found.associateWith(::faults).filterValues { it.isNotEmpty() })
    }

    @Test
    fun aLineThatNoPhoneCanFindIsNamedAtTheBindingAndNotRefused() {
        val lost =
            mapOf(
                """message(tove, "The pot is gone")""" to "only with its time",
                """message(tove, later, "The pot is gone")""" to "only with its time",
                """message(tove, 21:01, "The pot is gone")""" to "No message",
                """message(tove, 1 Mar 2031, "The pot is gone")""" to "No message",
                """message(rask, 21:00, "The pot is gone")""" to "No message",
                """message(tove, 21:00, "pot is gone")""" to "No message",
                """message(tove, 22:00, "Tomorrow")""" to "No message",
            )
        for ((source, words) in lost) {
            val fault = faults(source).single()
            assertEquals(Severity.WARNING, fault.severity, source)
            assertEquals(PIN_LINE to "e2.bind.toml", fault.ref?.line to fault.ref?.file, source)
            assertEquals(true, words in fault.message, "$source: ${fault.message}")
        }
    }

    /** The words of an old message stand on the pin itself. No chat has to show them. */
    @Test
    fun anOldMessageOnTheCardNeedsNoLine() {
        assertEquals(emptyList(), faults("""message(tove, 7 Aug 2026, "I have a key")""", "\ngrant = \"manual\""))
    }

    private fun faults(
        source: String,
        more: String = "",
    ) = SmallTitle(FIRST, SECOND, THIRD)
        .bind(TWO, "# Her pin.\n\n[[pin]]\nid = \"P01\"\nsource = '$source'$more")
        .with()
        .problems
        .filter { it.code == ProblemCode.BIND_PIN_SOURCE_UNREACHABLE }

    private companion object {
        const val TWO = 2
        const val PIN_LINE = 3
        const val FIRST = """
            @ Tove
            20:00 Tove: Good evening.
        """
        const val SECOND = """
            @ Tove
            21:00 Tove: The pot is gone.
            ? What now?
            - [ok] Look for it. => Tove: "Then ask Rask."
            + P01 | What she says | 7 Aug 2026: "I have a key"
            @ Rask
            21:05 Rask: Not me.
        """
        const val THIRD = """
            @ Tove
            22:00 Tove: Tomorrow it is back.
        """
    }
}
