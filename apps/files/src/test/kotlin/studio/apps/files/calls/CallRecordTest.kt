package studio.apps.files.calls

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.LogRowTarget
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** An operator's list of sixty calls. The shop was called four times, the last time over another tower. */
class CallRecordTest {
    private val paper = sixtyCalls

    @Test
    fun aTouchedNumberLeavesItsFourRowsUnderTheirNumbersOnThePaper() {
        val touched = paper.touch(persistentListOf(), Cell(LAST, NUMBER_CELL))
        assertEquals(SHOP, paper.value(touched.single()))
        assertEquals("7+6 18+10 41+22 59+17", paper.left(touched).joinToString(" ") { "${it.number}+${it.folded}" })
        val keep = assertNotNull(paper.keepLeft(CallState(touched, persistentSetOf())))
        assertEquals("calls 7, calls 18, calls 41, calls 59", keep.rows.joinToString { "${it.file} ${it.number}" })
        assertEquals("Keep these 4", words.text(keep))
    }

    /** Every paper counts its rows from one. What he has kept on another one is no mark on this. */
    @Test
    fun aRowThatWasKeptOnAnotherPaperIsNotMarkedHere() {
        val other = LogRowTarget(AssetId("other"), FIRST)
        assertEquals(setOf(LAST), paper.kept(listOf(other, paper.target(LAST))))
    }

    @Test
    fun aSecondTouchNarrowsAndTheSameColumnLetsGo() {
        val shop = paper.touch(persistentListOf(), Cell(FIRST, NUMBER_CELL))
        val both = paper.touch(shop, Cell(LAST, TOWER))
        assertEquals("$SHOP $FAR", both.joinToString(" ", transform = paper::value))
        assertEquals("59", paper.numbers(both))
        // One row has its own mark. A second button would only ask which one it means.
        assertNull(paper.keepLeft(CallState(both, persistentSetOf())))
        val tower = paper.touch(both, Cell(LAST, NUMBER_CELL))
        assertEquals(FAR, tower.joinToString(" ", transform = paper::value))
        assertEquals("12 33 59", paper.numbers(tower))
        assertEquals(paper.rows, paper.left(paper.touch(tower, tower.single())))
    }

    @Test
    fun theSameWordInAnotherColumnIsSomethingElse() {
        val odd = record("out 101 0:10 102", "in 102 0:20 101")
        assertEquals("1", odd.numbers(listOf(Cell(ONE, NUMBER_CELL))))
    }

    @Test
    fun aSavedNumberHasANameWhileItsOwnerIsInThePhone() {
        val saved = arrayOf("101" to BELL, "103" to BELL, "102" to "stranger")
        assertEquals("101 102 103 101", named(emptyList(), *saved))
        assertEquals("101 102 103 101", named(listOf(ThreadKind.GROUP, ThreadKind.SMS), *saved))
        assertEquals("Mr Bell 101, 102, Mr Bell 103, Mr Bell 101", named(ThreadKind.entries, *saved, between = ", "))
    }

    /** The script calls him by both numbers from the start. That two numbers are one man is for the player to find out. */
    @Test
    fun howTheScriptCallsSomebodyIsNoSavedNumber() {
        assertEquals("101 102 103 101", named(ThreadKind.entries))
        assertEquals("101 102 103 101", named(ThreadKind.entries, "104" to BELL))
        val odd = JsonObject(json(FOUR) + ("saved" to JsonArray(listOf(JsonPrimitive("101")))))
        assertEquals("101", CallRecord.read(FILE, odd, words, mapOf(BELL to "Mr Bell"))?.value(Cell(ONE, NUMBER_CELL)))
    }

    /** Two numbers of one person are two clues. They look different and they fold apart. */
    @Test
    fun aNameStandsBeforeItsNumberAndNeverInItsPlace() {
        val saved = json(FOUR, "101" to BELL, "103" to BELL)
        val paper = assertNotNull(CallRecord.read(FILE, saved, words, mapOf(BELL to "Mr Bell")))
        assertEquals("1 4", paper.numbers(listOf(Cell(ONE, NUMBER_CELL))))
        val row = paper.rows.first()
        assertEquals("00:00 · Out · Mr Bell 101 · 1:00 · A", row.printed)
        assertEquals("Mr Bell\n101", row.shown(NUMBER_CELL, LINE))
        assertEquals(listOf("Number"), paper.widest[NUMBER_CELL + PRINTED])
        val named = assertNotNull(CallRecord.read(FILE, json(sixty, SHOP to BELL), words, mapOf(BELL to "Mr Bell")))
        assertEquals("Row 7, 01:30, Out, Mr Bell, 4 0 1 1 4, 41 sec, Canal", named.heard(named.rows[FIRST.dec()]))
        assertEquals("Take off Mr Bell, 4 0 1 1 4", named.off(Cell(FIRST, NUMBER_CELL)))
    }

    @Test
    fun aPaperLiesAsHeLeftItAndLearnsANameWhileItIsOpen() {
        val paper = FoldedPaper(sixtyCalls)
        paper.fold(Cell(LAST, NUMBER_CELL))
        assertEquals("7 18 41 59", paper.left.joinToString(" ") { "${it.number}" })
        paper.record = savedCalls
        assertEquals("$WHO 40114", paper.left.first().shown(NUMBER_CELL))
        val again = FoldedPaper(savedCalls, mark = paper.mark())
        assertEquals(paper.touched to paper.left, again.touched to again.left)
        assertEquals(paper.list.firstVisibleItemIndex, again.list.firstVisibleItemIndex)
        // He had come by a search and opens the paper from the list now.
        val searched = FoldedPaper(savedCalls, LAST).apply { fold(Cell(LAST, NUMBER_CELL)) }
        assertEquals(paper.left, FoldedPaper(savedCalls, mark = searched.mark()).left)
        // A search has brought him to another row since, and that row must be there.
        assertEquals(savedCalls.rows, FoldedPaper(savedCalls, TOWER, paper.mark()).left)
        assertEquals(emptyList(), FoldedPaper(record("out 101 0:10 A"), mark = paper.mark()).touched)
    }

    /** Whatever a finger can do with a row stands in the list, under a name of its own. */
    @Test
    fun aScreenReaderHasTheSameActs() {
        val row = paper.rows[LAST.dec()]
        assertEquals("Row 59, 14:30, Out, 4 0 1 1 4, 41 sec, Mill", paper.heard(row))
        assertEquals("14:30 · Out · 40114 · 0:41 · Mill", row.printed)
        val acts = paper.acts(row, CallState(kept = persistentSetOf()))
        assertEquals("Keep, Only Out, Only 4 0 1 1 4, Only 41 sec, Only Mill", acts.joinToString { it.first })
        assertEquals(CallAct.Keep(persistentListOf(LogRowTarget(FILE, LAST))), acts.first().second)
        val folds = acts.map { it.second }.filterIsInstance<CallAct.Fold>().map { it.cell }
        assertEquals(row.cells.indices.map { Cell(LAST, it) }, folds)
        val touched = paper.touch(persistentListOf(), folds[NUMBER_CELL])
        val after = paper.acts(paper.left(touched).first(), CallState(touched, persistentSetOf(FIRST)))
        assertEquals("Let go, Only Out, Take off 4 0 1 1 4, Only 41 sec, Only Canal", after.joinToString { it.first })
        assertEquals("4 rows left, One row left", "${words.left(paper.left(touched).size)}, ${words.left(ONE)}")
    }

    /** Where nothing can be kept and nobody asks, there is no word about it. */
    @Test
    fun aRowAnswersOnlyWhileARowIsAskedFor() {
        val row = paper.rows.first()
        assertTrue(paper.acts(row, CallState()).all { it.second is CallAct.Fold })
        assertEquals("Use" to CallAct.Hold(ONE), paper.acts(row, CallState(asked = true)).first())
    }

    @Test
    fun whatIsKeptCanBeLetGoAgain() {
        val touched = persistentListOf(Cell(FIRST, NUMBER_CELL))
        val pins = paper.left(touched).map { LogRowTarget(FILE, it.number) }
        val foreign = LogRowTarget(AssetId("other"), ONE)
        val some = assertNotNull(paper.keepLeft(CallState(touched, paper.kept(listOf(pins.first(), foreign)))))
        assertEquals("Keep these 4" to pins, words.text(some) to some.rows)
        val state = CallState(touched, paper.kept(pins))
        val all = assertNotNull(paper.keepLeft(state))
        assertEquals("Let these 4 go" to pins, words.text(all) to all.rows)
        val one = paper.acts(paper.rows[FIRST.dec()], state).first()
        assertEquals("Let go" to CallAct.Keep(persistentListOf(pins.first()), keep = false), one)
        assertNull(paper.keepLeft(CallState(kept = state.kept)))
        assertNull(paper.keepLeft(CallState(touched)))
    }

    /** His notebook has sixty places. A touch on a common tower must not take them all, and a full one only gives back. */
    @Test
    fun aNotebookIsNotFilledByOneTouch() {
        val canal = CallState(persistentListOf(Cell(FIRST, TOWER)), persistentSetOf())
        assertEquals("57 rows left", words.left(paper.left(canal.touched).size))
        assertNull(paper.keepLeft(canal))
        val shop = CallState(persistentListOf(Cell(FIRST, NUMBER_CELL)), persistentSetOf(FIRST), room = false)
        assertNull(paper.keepLeft(shop))
        val (kept, other) = paper.left(shop.touched).map { row -> paper.acts(row, shop).first().first }
        assertEquals("Let go, Only Out", "$kept, $other")
        val all = paper.kept(paper.left(shop.touched).map { paper.target(it.number) })
        assertEquals("Let these 4 go", paper.keepLeft(shop.copy(kept = all))?.let(words::text))
    }

    /** Four rows and three places: a touch that keeps some of them would leave him to find out which. */
    @Test
    fun manyAreOfferedOnlyWhenAllOfThemFit() {
        val touched = persistentListOf(Cell(FIRST, NUMBER_CELL))
        val all = assertNotNull(paper.keepLeft(CallState(touched, persistentSetOf())))
        assertEquals(all, CallActions(fits = { it == all.rows }).offer(all))
        val full = CallActions(fits = { false })
        assertNull(full.offer(all))
        assertEquals(all.copy(keep = false), full.offer(all.copy(keep = false)))
    }

    /** Every word in another script is measured. It is cut after twelve letters as they are written, never inside one. */
    @Test
    fun theColumnsAreAsWideAsTheirWidestWord() {
        val wide = { row: String -> record(row).widest.map { it.joinToString(" ") } }
        assertEquals(
            listOf("1", "00:00", "Missed", "Number", "– Length", "MillStreetEx"),
            wide("missed 101 – MillStreetExchange"),
        )
        assertEquals(listOf("1", "00:00", "Call", "Number", "Length", "Canal"), wide("in 101 0:10 Old_Canal_Road"))
        assertEquals("$HINDI Tower", wide("in 101 0:10 $HINDI").last())
        assertEquals("${HINDI + HINDI}मीना Tower", wide("in 101 0:10 ${HINDI.repeat(TOWER)}").last())
    }

    @Test
    fun aLengthIsSaidAsALengthAndANumberDigitByDigit() {
        val said = { row: String -> record(row).let { it.heard(it.rows.single()) } }
        assertEquals("Row 1, 00:00, In, + 4 4 0 0 1, 4 min 32 sec, 7:15", said("in +44_001 4:32 7:15"))
        assertEquals("Row 1, 00:00, In, 101, 9 sec, A", said("in 101 0:09 A"))
        assertEquals("Row 1, 00:00, In, unknown, 64 min 5 sec, A", said("in unknown 1:04:05 A"))
    }

    @Test
    fun anEmptyCellIsNotTouchedAndNotRead() {
        val paper = record("missed 40114 – –")
        val row = paper.rows.single()
        assertEquals("Row 1, 00:00, Missed, 4 0 1 1 4", paper.heard(row))
        assertEquals("Only Missed, Only 4 0 1 1 4", paper.acts(row, CallState()).joinToString { it.first })
    }

    @Test
    fun anotherRegisterIsNoCallRecord() {
        val good = json(listOf("out 101 0:10 A"))
        val read = { record: JsonObject? -> CallRecord.read(FILE, record, words) }
        assertEquals("Call Number Length Tower", read(good)?.headings?.joinToString(" "))
        assertNull(read(JsonObject(good - "form")))
        assertNull(read(JsonObject(good - "rows")))
        assertNull(read(json(emptyList())))
        assertNull(read(json(listOf("out 101 0:10"))))
        assertNull(read(null))
    }
}

private fun CallRecord.numbers(touched: List<Cell>) = left(touched).joinToString(" ") { "${it.number}" }

private val FOUR = listOf("out 101 1:00 A", "out 102 1:00 A", "out 103 1:00 A", "in 101 1:00 A")
private val sixty = sixtyCalls.rows.map { "out ${it.cells[NUMBER_CELL]} 0:41 Canal" }

/** The numbers of four calls as he sees them who has the conversations of the kinds that are [open]. */
private fun named(
    open: Collection<ThreadKind>,
    vararg saved: Pair<String, String>,
    between: String = " ",
): String {
    val bell = Contact(ContactId(BELL), "Mr Bell", listOf("101", "103"))
    val stranger = Contact(ContactId("stranger"), "Somebody", listOf("102"), ContactKind.UNKNOWN_NUMBER)
    val threads =
        listOf(ThreadKind.CHAT to bell, ThreadKind.GROUP to bell, ThreadKind.SMS to stranger).map { (kind, whom) ->
            ThreadDef(ThreadId("$kind"), "$kind", kind, "$kind", AppId("chat"), listOf(whom.id))
        }
    val people = Cast(listOf(bell, stranger), threads).people(open.map { ThreadId("$it") })
    val paper = checkNotNull(CallRecord.read(FILE, json(FOUR, *saved), words, people))
    return paper.rows.joinToString(between) { it.shown(NUMBER_CELL) }
}
