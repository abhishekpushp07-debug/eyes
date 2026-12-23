package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.bind.StagingBinding
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class StagingBindingTest {
    @Test
    fun cuesAndHoldLimits() {
        fun stage(hold: String) =
            StagingBinding.read(
                firstAnchors,
                block(
                    "stage",
                    """at='event("22:21 · ~Khata removed")'
                |hold=$hold
                |cue='sting.removed'
                    """.trimMargin(),
                ),
            )
        val value = assertNotNull(stage("2.5").getOrNull())
        assertEquals("2.5", value.hold.toString())
        assertEquals("sting.removed", value.cue)
        assertEquals(ProblemCode.BIND_HOLD_TOO_LONG, stage("20").problemsOrEmpty().single().code)
    }
}
