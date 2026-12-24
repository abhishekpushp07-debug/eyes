package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.bind.DocBinding
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class DocBindingTest {
    @Test
    fun infoAndDisagreement() {
        val info =
            block(
                "info",
                """thread='group-court-room-6'
            |created='14 March 2020'
            |pinned=['Rohit Sanghvi','Yash Bhatia']
            |members=[{name='Rohit',removed='23:52'},{name='Yash',removed='13:10'}]
            |pin='P02'
            |text='Different fixture description'
                """.trimMargin(),
            )
        val result = DocBinding.read(firstAnchors, "info", info)
        val parsed = assertNotNull(result.getOrNull()).block
        assertEquals("14 March 2020", parsed["created"])
        assertEquals(listOf("Rohit Sanghvi", "Yash Bhatia"), parsed.strings("pinned"))
        assertEquals(listOf("23:52", "13:10"), parsed.children("members").map { it["removed"] })
        assertEquals(ProblemCode.BIND_DOCUMENT_MISMATCH, result.problemsOrEmpty().single().code)
    }

    @Test
    fun validatesCalendarDatesAndRemovalTimes() {
        val info = "thread='group-court-room-6'\n"
        for (bad in listOf(
            "created='someday'",
            "created='29 Feb 2025'",
            "members=[{name='A',removed='99:99'}]",
            "members=[{name='A',removed='31 Feb 2024 23:52'}]",
            "members=[{removed='23:52'}]",
        )) {
            val result = DocBinding.read(firstAnchors, "info", block("info", info + bad))
            assertEquals(ProblemCode.BIND_INVALID, result.problemsOrEmpty().single().code)
        }
    }

    @Test
    fun logRowsNeedARealTimeAndText() {
        for (row in listOf("time='99:99',text='Open'", "time='12:00'")) {
            val result = DocBinding.read(firstAnchors, "log", block("log", "id='log'\nrows=[{$row}]"))
            assertEquals(ProblemCode.BIND_INVALID, result.problemsOrEmpty().single().code)
        }
    }
}
