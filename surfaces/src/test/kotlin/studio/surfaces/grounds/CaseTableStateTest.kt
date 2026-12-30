package studio.surfaces.grounds

import studio.engine.query.Cases
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.surfaces.cross.EvidenceRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CaseTableStateTest {
    private val tag = Target.Pin(PinId("P01"))
    private val sheet = Target.Pin(PinId("P02"))
    private val note = Target.Message(ThreadId("tarn"), "The bus was late.")
    private val rows = listOf(row("pin:P01", tag), row("pin:P02", sheet), row("message:tarn:4", note))
    private val key = ClaimId("key")
    private val time = ClaimId("time")

    @Test
    fun `a fetched paper lands on the table it was fetched for and not on a later one`() {
        val first = CaseTableState()
        val errand = assertNotNull(first.send())
        first.leave()
        val later = CaseTableState()
        assertNotNull(later.send())

        assertFalse(errand.land(note))
        assertEquals(emptyList(), first.papers())
        assertEquals(emptyList(), later.papers())
    }

    @Test
    fun `an errand brings one paper and an older errand brings none`() {
        val table = CaseTableState()
        val forgotten = assertNotNull(table.send())
        val errand = assertNotNull(table.send())

        assertFalse(forgotten.land(tag))
        assertTrue(errand.land(note))
        assertTrue(table.wandered)
        assertFalse(errand.land(sheet))
        assertEquals(listOf<Target>(note), table.papers())
    }

    @Test
    fun `a paper whose row comes a moment later is kept and lies there again`() {
        val kept = mutableListOf<Laid>()
        val table = CaseTableState(keep = kept::add)
        listOf(rows.first().target, note).forEach(table::lay)
        table.fit(listOf(key), rows.drop(1))
        assertEquals(listOf<Target>(note), table.papers())
        table.take(note)
        assertEquals(listOf(rows.first().target), kept.last().papers.toList())
        table.fit(listOf(key), rows)
        assertEquals(listOf(rows.first().target), table.papers())
    }

    @Test
    fun `a paper that already lies there brings him back without a double`() {
        val table = laid(tag)
        assertTrue(assertNotNull(table.send()).land(tag))
        assertEquals(listOf<Target>(tag), table.papers())
        assertFalse(table.lay(tag))
    }

    @Test
    fun `the table survives a restart of the process`() {
        val table = laid(sheet, note, tag)
        table.choose(time)
        val saved = table.save(rows)
        assertFalse(saved.any { "bus" in it })

        val again = CaseTableState(CaseTableState.restored(saved, rows.reversed()))
        assertEquals(table.table.value, again.table.value)

        val without = CaseTableState(CaseTableState.restored(saved, rows - rows.first()))
        assertEquals(listOf(sheet, note), without.papers())
        assertEquals(Laid(), CaseTableState.restored(CaseTableState().save(rows), rows))
    }

    @Test
    fun `two quick taps say the sentence once`() {
        val table = laid(tag)
        table.say()
        val said = assertIs<Stage.Said>(table.stage())
        table.say()
        assertSame(said, table.stage())

        table.answer(said, refused(Cases.Weak.Missing))
        table.say()
        assertIs<Stage.Said>(table.stage())
        table.answer(said, refused(Cases.Weak.Missing))
        assertIs<Stage.Said>(table.stage(), "An answer to an older sentence says nothing about this one")
    }

    @Test
    fun `nothing moves while the listener thinks`() {
        val table = laid(tag, note)
        table.choose(key)
        table.say()
        val before = table.table.value

        table.take(tag)
        table.choose(time)
        assertFalse(table.lay(sheet))
        assertNull(table.send())
        assertEquals(before, table.table.value)
        table.reopen()
        assertEquals(before.copy(stage = Stage.Open), table.table.value)
    }

    @Test
    fun `a refusal clears nothing and goes away with what it was about`() {
        val table = laid(tag, note)
        table.refuse(Cases.Weak.Foreign(note))
        assertEquals(note, table.table.value.strange)
        assertEquals(listOf(tag, note), table.papers())
        assertTrue(table.lay(sheet))
        assertEquals(note, table.table.value.strange)
        assertNull(table.table.value.refused, "now he may speak again")
        table.take(note)
        assertEquals(Laid(papers = table.table.value.papers), table.table.value)

        table.refuse(Cases.Weak.Missing)
        assertTrue(table.table.value.lacks)
        assertTrue(table.lay(note))
        assertFalse(table.table.value.lacks)
        table.refuse(Cases.Weak.Foreign(note))
        table.refuse(Cases.Weak.Missing)
        assertNull(table.table.value.strange)
    }

    @Test
    fun `the table is full at the same number in every case and nothing can be said over an empty one`() {
        val table = CaseTableState(most = rows.size.dec())
        table.say()
        assertEquals(Stage.Open, table.stage())
        assertTrue(table.lay(tag))
        assertTrue(table.lay(sheet))
        assertFalse(table.lay(note))
        assertNull(table.send())
    }

    @Test
    fun `a new frame keeps what he may still lay and chooses the only sentence`() {
        val table = laid(tag, note)
        table.choose(key)
        table.fit(listOf(key, time), rows)
        assertEquals(key, table.table.value.sentence)
        table.fit(listOf(time), rows - rows.first())
        assertEquals(Laid(time, table.table.value.papers), table.table.value)
        assertEquals(listOf<Target>(note), table.papers())
        table.fit(listOf(key, ClaimId("lamp")), rows)
        assertNull(table.table.value.sentence)
    }

    private fun laid(vararg papers: Target) = CaseTableState().also { table -> papers.forEach { table.lay(it) } }

    private fun row(
        key: String,
        target: Target,
    ) = EvidenceRow(key, target, key)

    private fun refused(weak: Cases.Weak) = Stage.Refused(weak)

    private fun CaseTableState.refuse(weak: Cases.Weak) {
        say()
        answer(assertIs<Stage.Said>(stage()), refused(weak))
    }

    private fun CaseTableState.stage() = table.value.stage

    private fun CaseTableState.papers(): List<Target> = table.value.papers
}
