package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.sem.NoteReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class BrokenNotesTest {
    @Test
    fun aKnownWordThatCannotBeReadSaysHowToWriteIt() {
        for (text in BROKEN.lines()) {
            val reading = NoteReader.read(text, AT)
            assertNull(reading.note, text)
            val problem = assertNotNull(reading.problem, text)
            assertEquals(
                listOf(ProblemCode.BIND_INVALID, Severity.ERROR, AT),
                problem.run { listOf(code, severity, ref) },
            )
            val word = reading.word?.text ?: "HINT 1"
            assertTrue("'# $word: " in problem.message, problem.message)
        }
    }

    private companion object {
        const val LINE = 8
        val AT = SourceRef("e1.story", LINE)
        val BROKEN =
            """
            PHONE:
            PHONE: Asha, from dawn
            PHONE: Asha, 25.10
            PHONE: Asha, 9.75
            PHONE: Asha, at 9 am
            PHONE: Asha, her old one, 09:05
            AWAY: 09:00
            AWAY: 09:00 to 25:00
            SAME: the one above
            SEEN: later
            HOW:
            HOW: film, second 9
            HOW: film V0101, second 11 to 9
            HOW: film V0101, second nine
            HOW: film V0101, from 9 to 11
            HOW: film V0101, 9-11
            HOW: film V0101, 0.09
            HOW: FILM, second 9
            HOW: search “blue” twice
            HOW: object on the table
            HOW: search "blue" twice
            LOCKED: G0201, opens in chapter five
            LOCKED: G0201, opens at chapter 5
            LOCKED: G0201, until chapter 5
            REAL TIME: from 09:10
            REAL TIME: soon
            REAL TIME: from 09:10 to 09:10
            REAL TIME: from 09:14 to 09:10
            REAL TIME: 61 minutes
            DRAFT: hers
            FUSE: short
            FUSE: 0
            IF NO ANSWER: he leaves
            MEDIA: P0101 and one more
            HINT 1:
            HINT 3: Look.
            HINT: Look.
            TICKS:
            THEN:
            MEANT:
            """.trimIndent()
    }
}
