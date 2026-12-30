package studio.engine.query

import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.StoryDate
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Op
import studio.script.model.ir.PinDef
import studio.script.model.story.Label
import studio.script.model.story.LedgerTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// The numbers are items of the small story written beside them.
@Suppress("MagicNumber")
internal class LedgerLabelTest {
    private val glove = PinId("P01")
    private val ring = PinId("P02")
    private val paper =
        FileDef(
            AssetId("bag"),
            FileDetails("harbour", "Bag 31", StoryDate(2031, 3, 1)),
            FileContent.OldChat(TOVE_CHAT),
            FileVisibility.Always,
        )
    private val open = FileDirectory(emptyList(), listOf(paper))
    private val story =
        WatchStory(
            emptyList(),
            listOf(inThread(ONA_CHAT), say(ONA, "Look"), Op.Grant(glove), Op.Grant(ring), say(ONA, "Well?")),
            pins = listOf(PinDef(glove, "A glove", "Grey wool"), PinDef(ring, "A ring", "Tin")),
            direction =
                mapOf(
                    LedgerTable.NAME to LedgerTable.TABLE.encode(LedgerTable(labels = listOf(Label(glove, paper.id)))),
                ),
        )

    @Test
    fun aPaperHangsOnAThingOnceHeHasBoth() {
        val nothing = FileDirectory(emptyList(), emptyList())
        assertNull(Ledgers.label(story.frame(1), open, glove), "he does not have the thing yet")
        assertNull(Ledgers.label(story.frame(), nothing, glove), "he cannot open the paper yet")
        assertEquals(paper, Ledgers.label(story.frame(2), open, glove))
        assertNull(Ledgers.label(story.frame(), open, ring), "nothing hangs on it")
    }

    @Test
    fun aTitleWithoutLedgersHasNoLabels() {
        val plain = WatchStory(emptyList(), listOf(inThread(ONA_CHAT), say(ONA, "Look")))
        assertNull(Ledgers.label(plain.frame(), open, glove))
    }
}
