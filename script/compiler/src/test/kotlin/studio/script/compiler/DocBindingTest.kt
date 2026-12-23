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
}
