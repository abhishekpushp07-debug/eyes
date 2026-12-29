package studio.script.compiler

import org.junit.Rule
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.PhoneTurns
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A message of last week cannot arrive now. It lies on the phone when the player takes it up. */
internal class LaidBeforeTest {
    @get:Rule
    val rig = PhoneRig()

    private fun EpisodePack.laid(): List<List<String>> =
        assertNotNull(PhoneTurns.TABLE.of(this)).away.map { rows ->
            ops
                .subList(
                    rows.from,
                    rows.to.inc(),
                ).filterIsInstance<Op.Say>()
                .map { "${rows.phone.value} ${it.at?.date}" }
        }

    @Test
    fun aLineOfAnEarlierDayLiesThereAlready() {
        val (_, pack) = rig.played(WEEK)
        assertEquals(
            listOf(listOf("kit 30 Dec 2029", "kit 31 Dec 2029"), listOf("kit 29 Dec 2029")),
            pack.laid(),
        )
    }

    /** The day of the episode is the day on which its first phone is taken up. */
    @Test
    fun theFirstPhoneHasAPastToo() {
        val (_, pack) = rig.played("# PHONE: Ash, from 09:00\n@ Kit\n31 Dec 2029 Kit: Rain.\n09:01 Kit: Sun.\n! 09:30 · Kit: Later")
        assertEquals(listOf(listOf("ash 31 Dec 2029")), pack.laid())
        assertEquals("09:01", pack.firstAuthoredTime?.clock.toString())
    }

    private companion object {
        val WEEK =
            """
            # PHONE: Ash, from 09:00
            @ Kit
            09:01 Kit: Where?
            # PHONE: Kit, from 09:20
            @ Ash
            30 Dec 2029 Ash: Bring the key.
            31 Dec 2029 Kit: Tomorrow.
            09:21 Ash: Now?
            @ GROUP · Crew
            29 Dec 2029 Nana: Snow.
            09:22 Nana: Good.
            ! 09:30 · Kit: Later
            """.trimIndent()
    }
}
