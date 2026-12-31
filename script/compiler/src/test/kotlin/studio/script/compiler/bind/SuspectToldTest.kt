package studio.script.compiler.bind

import org.junit.Test
import studio.kernel.ContactId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.story.SuspectTable
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Under one message of a later evening whoever had named this person reads that he said so. */
internal class SuspectToldTest {
    private fun suspects(vararg changes: Pair<String, String>) = WrittenTitle().change(SUSPECTS, *changes)

    /** The line is in the pack of its own evening and in no other, so an early pack does not say who it was. */
    @Test
    fun onlyThePackOfTheLineKnowsWhomItNames() {
        val packs = suspects().season().episodes.map { it.pack }
        val told = packs.map { SuspectTable.TABLE.of(it)?.told }
        assertEquals(listOf(emptyList(), emptyList(), emptyList()), told.dropLast(ONE))
        val line = assertNotNull(told.last()).single()
        assertEquals(ContactId("sedge"), line.contact)
        val said = packs.last().ops[line.pc] as Op.Say
        assertEquals("I took the folder. It has my own letters in it.", (said.body as Body.Text).text)
    }

    @Test
    fun aLineUnderWhichNobodyReadsItIsRefused() {
        assertEquals(expected, bad.mapValues { (_, title) -> title.faults().joinToString() })
    }

    private val bad =
        mapOf(
            "told before any night" to suspects(TOLD to "told = $FIRST_DAY\n"),
            "told by a paper" to suspects(TOLD to "told = 'e4 pin(P11)'\n"),
            "one message for two" to suspects(WICK_SAID to "$WICK_SAID\n${TOLD.trim()}"),
            "told by himself" to
                suspects(TOLD to "told = 'e4 message(olm, 08:41, \"Here is what\")'\n")
                    .change("seasons/s1/e4.story", "08:41 Olm: Here is" to "08:41 Ash: Here is"),
        )

    private val unread =
        "Under this line nobody reads that he said so. Take a message that somebody else writes to him."
    private val expected =
        mapOf(
            "told before any night" to
                "suspects.toml:16 Nobody can have said so yet: no night before this message asks about \"+44 072\". " +
                "Take a later message.",
            "told by a paper" to "suspects.toml:16 $unread",
            "one message for two" to
                "suspects.toml:17 This message says already that it was \"Wick\". Take another one for \"+44 072\".",
            "told by himself" to "suspects.toml:16 $unread",
        )

    private companion object {
        const val ONE = 1
        const val FIRST_DAY = "'e1 message(floor, 08:42, \"Not me\")'"
        const val WICK_SAID = "'e1 message(floor, 08:43, \"Nor me\")'"
    }
}
