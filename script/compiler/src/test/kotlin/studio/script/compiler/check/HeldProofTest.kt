package studio.script.compiler.check

import studio.kernel.Severity
import studio.script.compiler.SmallTitle
import kotlin.test.Test
import kotlin.test.assertContains

/** Two people at one hour, and the row of one of them hangs on more answers than can be walked through. */
internal class HeldProofTest {
    @Test
    fun whatCannotBeWalkedThroughIsSaid() {
        val asks =
            List(FLAGS) {
                "09:00 Tove: Number $it?\n? Number $it?\n- [ok] Yes $it => A. {A$it}\n- [ok] No $it => B. {B$it}\n"
            }
        val given = "given = '${List(FLAGS) { "A$it" }.joinToString("+")}'\n"
        val title = SmallTitle("@ Tove\n" + asks.joinToString("") + "09:59 Tove: Bye")
        val found = title.with("ledger" to held("tove") + held("rask") + given).problems
        assertContains(found.single { it.severity == Severity.ERROR }.message, "Not checked")
    }

    private fun held(by: String) =
        "[[held]]\nthing = 'bag'\nby = '$by'\nfrom = '14 Nov 2029, 01:00'\nuntil = '14 Nov 2029, 01:59'\n"

    private companion object {
        const val FLAGS = 18
    }
}
