package studio.engine.vm

import studio.engine.world.Attempt
import studio.engine.world.Pending
import studio.engine.world.World
import studio.kernel.AppId
import studio.script.model.ir.Details
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

internal class AppJournalTest {
    @Test
    fun sessionRetainsThePanelReferenceButStillRedactsTypedText() {
        val before = World()
        val changed = Step(World(Pending(mapOf(3 to Attempt(listOf(1))))))
        val journal = Journal()
        val panel = Input.Submit(3, Details(Target.App(AppId("notes"))))
        assertSame(journal, journal.append(panel, before, Step(before)))
        assertSame(panel, journal.append(panel, before, changed).inputs.single())
        val typed = Input.Submit(3, Target.Text("sample"))
        assertEquals(Input.Choose(3, 1), journal.append(typed, before, changed).inputs.single())
    }
}
