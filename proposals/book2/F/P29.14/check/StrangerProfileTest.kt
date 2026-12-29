package check

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import studio.apps.chat.live.StrangerStrip
import studio.kernel.Outcome
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.manifest.strangerProfile
import studio.script.model.NumberId
import studio.script.model.StrangerPolicy

class StrangerProfileTest {
    private val ref = SourceRef("phone", 5)

    @Test
    fun onlyRefusedNeedsALexiconEntry() {
        for (mode in listOf(null, "disabled")) {
            assertSame(StrangerPolicy.Disabled, strangerProfile(mode, null, ref).getOrNull())
        }
        assertSame(StrangerPolicy.Hidden, strangerProfile("hidden", null, ref).getOrNull())
        val policy = checkNotNull(strangerProfile("refused", "token", ref).getOrNull())
        val strip = StrangerStrip(NumberId("••1"), policy)
        strip.press(StrangerStrip.Button.BLOCK)
        strip.confirm(assertIs<StrangerStrip.ConfirmBlock>(strip.overlay))
        assertEquals("token", assertIs<StrangerStrip.Refusal>(strip.overlay).line)
    }

    @Test
    fun missingBlankOrMultilineRefusalsHaveTheExactSourceDiagnostic() {
        for (line in listOf(null, "", "  ", "a\nb", "a\rb", "a\u0085b", "a\u2028b", "a\u2029b", "a\u0000b")) {
            val issue = assertIs<Outcome.Err>(strangerProfile("refused", line, ref)).problems.single()
            assertEquals("MANIFEST_STRANGER_LINE_MISSING", issue.message)
            assertEquals(Severity.ERROR, issue.severity)
            assertEquals(ref, issue.ref)
        }
        assertIs<Outcome.Err>(strangerProfile("invalid", "token", ref))
    }
}
