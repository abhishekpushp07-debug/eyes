package studio.surfaces

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.query.recordedToolMisses
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.surfaces.compare.ComparePick

class ComparePickTest {
    @Test
    fun unlistedVisibleFilesReachTheEngineBeforeTheListedFileEndsTheQuestion() {
        val listed = Target.File(DOCUMENT)
        val other = Target.File(LOG)
        ClockFixture(listed, tool = "compare").use { run ->
            val frame = run.session.state.value
            run.uncover()
            val files =
                runBlocking {
                    listOf(listed, other).associateWith { checkNotNull(run.file(it.id).read(run.session)) }
                }
            val picker = ComparePick(files.keys.toList(), setOf(Unit)) { Unit }
            assertEquals(setOf(listed, other), picker.candidates.toSet())

            fun controls() =
                run.mount().let { owner ->
                    owner.start()
                    checkNotNull(owner.present { it is Target.File && files[it]?.visible?.invoke() == true })
                }

            val first = controls()
            assertTrue(picker.pick(listed))
            val replaced = checkNotNull(picker.selected)
            assertTrue(picker.pick(other))
            assertFalse(picker.confirm(replaced, first::submit))
            run.drain()
            assertEquals(frame.committedInputs, run.session.state.value.committedInputs)
            assertTrue(picker.confirm(checkNotNull(picker.selected), first::submit))
            run.drain()
            val miss = Input.Submit(ZERO, other)
            assertEquals(listOf(miss), run.inputs)
            assertEquals(
                mapOf(ZERO to ONE),
                run.session.state.value
                    .recordedToolMisses(),
            )

            val second = controls()
            assertTrue(picker.pick(listed))
            assertTrue(picker.confirm(checkNotNull(picker.selected), second::submit))
            run.drain()
            assertEquals(listOf(miss, Input.Submit(ZERO, listed)), run.inputs)
            assertTrue(run.session.state.value.view.ended)
        }
    }

    @Test
    fun modifyingThePublishedListCannotIntroduceAnUnseenCandidate() {
        val revealed = mutableListOf("one", "two")
        val picker = ComparePick(revealed, setOf(Unit)) { Unit }
        revealed.add("hidden")
        assertThrows(UnsupportedOperationException::class.java) {
            (picker.candidates as MutableList<String>).add("hidden")
        }
        assertFalse(picker.pick("hidden"))
        assertEquals(listOf("one", "two"), picker.candidates)
    }

    @Test
    fun confirmationUsesTheRevealedInstanceEvenWhenAnOlderCopyHasTheSameId() {
        val current = String(charArrayOf('x'))
        val earlier = String(charArrayOf('x'))
        val picker = ComparePick(listOf(current), setOf(Unit)) { Unit }
        assertTrue(picker.pick(earlier))
        val pick = checkNotNull(picker.selected)
        assertTrue(picker.confirm(pick) { submitted -> assertTrue(submitted === current) })
        assertFalse(picker.confirm(pick) { error("duplicate") })
    }

    @Test
    fun swappingAndChoosingUnlistedItemsStayIndependentOfWriterOptions() {
        val files = listOf("file-a", "file-b")
        val picker = ComparePick(files + "pin-a", setOf("file")) { it.substringBefore('-') }
        val submitted = mutableListOf<String>()
        assertEquals(files, picker.candidates)
        assertFalse(picker.pick("pin-a"))
        assertTrue(picker.pick(files.first()))
        val earlier = checkNotNull(picker.selected)
        assertTrue(picker.pick(files.last()))
        assertFalse(picker.confirm(earlier, submitted::add))
        assertTrue(submitted.isEmpty())
        assertTrue(picker.confirm(checkNotNull(picker.selected), submitted::add))
        assertTrue(picker.pick(files.first()))
        assertFalse(picker.confirm(earlier, submitted::add))
        assertTrue(picker.confirm(checkNotNull(picker.selected), submitted::add))
        assertEquals(files.reversed(), submitted)
    }
}
