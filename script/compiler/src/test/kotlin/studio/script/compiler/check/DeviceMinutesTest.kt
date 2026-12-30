package studio.script.compiler.check

import studio.kernel.Severity
import studio.script.compiler.SmallTitle
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** The script and the page of devices tell the player the same minute. */
internal class DeviceMinutesTest {
    private val held = "[[device]]\nid = 'tablet'\nname = 'Old tablet'\nplace = 'Harbour'\nby = 'tove'"

    private fun faults(
        before: String,
        said: String = "09.01",
        file: String = held,
    ): List<String> {
        val line = "* Your account is open in 2 places \u00b7 this phone \u00b7 Old tablet, Harbour, last active $said"
        val title =
            SmallTitle("@ Tove\n09:01 Tove: I read you on the old one.\n$before\n$line\n09:09 Tove: Still here.")
        val found = title.with("watch" to file).problems.filter { it.code == WatchCodes.ROW }
        assertEquals(emptyList(), found.filter { it.severity != Severity.WARNING })
        return found.map { it.message }
    }

    @Test
    fun theLastWordsOfItsHolderAreItsMinute() {
        assertEquals(emptyList(), faults("@ Rask\n09:05 Rask: Hello."))
        assertContains(
            faults("@ Rask\n09:05 Rask: Hello.", "09.05").single(),
            "at 09:05 here, but the page of devices says 09:01.",
        )
        assertContains(faults("@ GROUP \u00b7 Yard\n09:06 Tove: Hello.").single(), "says 09:06.")
    }

    @Test
    fun aBranchLeavesTwoMinutesOpen() {
        val branch = "? Ask?\n- [ok] Yes => {ASKED}\n- [ok] No => Fine.\n% IF ASKED | More\n09:04 Tove: Hello.\n% END"
        assertEquals(emptyList(), faults(branch))
        assertEquals(emptyList(), faults(branch, "09.04"))
        assertContains(faults(branch, "09.03").single(), "says 09:04 or 09:01.")
    }

    /** When she answers is up to the player, so no minute is wrong there. */
    @Test
    fun anAnswerThatLetsHerWriteLeavesTheMinuteOpen() {
        assertEquals(emptyList(), faults("? Ask?\n- [ok] Yes => Tove: \"I do.\"\n- [ok] No => Fine.", "09.05"))
    }

    /** Then the page shows the minute at which it came in, and that is the minute of this line. */
    @Test
    fun aDeviceThatThisLineLetsInWasInUseThen() {
        val late = "$held\nfrom = 'e1 event(\"Your account is\")'"
        assertEquals(emptyList(), faults("@ Rask\n09:05 Rask: Hello.", "09.05", late))
    }

    @Test
    fun nobodyHoldsItSoThePageKnowsNoMinute() {
        assertContains(faults("", file = held.substringBefore("\nby")).single(), "the page of devices says no minute.")
        assertEquals(emptyList(), faults("", file = held.replace("Old tablet", "Lamp desk")))
    }
}
