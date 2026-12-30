package studio.script.compiler

import studio.kernel.FlagExpr
import studio.kernel.ProblemCode
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.PinBinding
import studio.script.compiler.resolve.BranchBlock
import studio.script.model.ir.GrantMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class PinBindingTest {
    @Test
    fun archivedSourceAndBranchOnlyMessage() {
        val source =
            block(
                "pin",
                """id="P03"
            |grant="manual"
            |source='message(yash-bhatia, 7 Aug 2026, "Samar uncle")'
                """.trimMargin(),
            )
        assertEquals(GrantMode.MANUAL, PinBinding.read(firstAnchors, source).getOrNull()?.mode)
        val other =
            block(
                "pin",
                """id="P03"
            |grant="manual"
            |source='message(maa, 06:41, "[photo]")'
                """.trimMargin(),
            )
        val message = firstAnchors.items.indexOfFirst { it.ref.line == PHOTO_LINE }
        val condition = assertNotNull(FlagExpr.parse("X").getOrNull())
        val ep = firstAnchors.episode.copy(branches = listOf(BranchBlock(condition, message, message)))
        val result = PinBinding.read(Anchors(firstAnchors.tree, ep), other)
        assertEquals(ProblemCode.BIND_PIN_SOURCE_UNREACHABLE, result.problemsOrEmpty().single().code)
    }

    @Test
    fun aPictureOfAClipCanBeTheSource() {
        fun read(source: String) =
            PinBinding.read(firstAnchors, block("pin", "id=\"P03\"\ngrant=\"manual\"\nsource='$source'"))
        assertEquals("moment(room, 310, 4)", read("moment(room, 310, 4)").getOrNull()?.source)
        assertEquals("moment(room, 310)", read("moment(room, 310)").getOrNull()?.source)
        for (wrong in listOf("moment(room)", "moment(room, late)", "moment(, 310)")) {
            assertEquals(ProblemCode.BIND_INVALID, read(wrong).problemsOrEmpty().single().code, wrong)
        }
    }

    private companion object {
        const val PHOTO_LINE = 7
    }
}
