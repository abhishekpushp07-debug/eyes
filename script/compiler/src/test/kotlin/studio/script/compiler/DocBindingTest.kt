package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.bind.DocBinding
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class DocBindingTest {
    @Test
    fun optionalLogColumnsRequireOneCellPerHeadingOnEveryRow() {
        fun log(
            columns: String,
            row: String,
        ): DocBinding? {
            val body = "id='desk'\n$columns\nrows=[{time='12:30',text='Opened'$row}]"
            return DocBinding.read(firstAnchors, "log", block("log", body)).getOrNull()
        }

        val columns = "columns=['Gate','Desk']"
        val two = ",cells=['East','Blue']"
        val legacy = assertNotNull(log("", ""))
        assertEquals(emptyList(), legacy.block.strings("columns"))
        val body = assertNotNull(log(columns, two)).block
        assertEquals(listOf("Gate", "Desk"), body.strings("columns"))
        assertEquals(listOf("East", "Blue"), body.children("rows").single().strings("cells"))
        assertNull(log(columns, ""))
        assertNull(log(columns, ",cells=['East']"))
        assertNull(log("", two))
        val empty = block("log", "id='desk'\nrows=[]")
        assertNull(DocBinding.read(firstAnchors, "log", empty).getOrNull())
    }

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
}
