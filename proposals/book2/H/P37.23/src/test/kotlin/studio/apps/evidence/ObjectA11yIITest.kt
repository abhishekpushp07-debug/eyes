package studio.apps.evidence

import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.`object`.ObjectA11yII
import studio.apps.evidence.`object`.ObjectA11yII.*

class ObjectA11yIITest {
    private val requests = mutableListOf<Request>()
    private val speech = mutableListOf<String>()
    private val parts = listOf(Named("p1", "Ring"), Named("p2", "Edge"), Named("p3", "Face"))
    private val tag = Item("a", "Tag", parts, listOf(Named("s1", "Before"), Named("s2", "After")))
    private val key = Item("b", "Key", listOf(Named("p4", "Bow"), Named("p5", "Tooth"), Named("p6", "Tip")))
    private val labels = PairLabels("Upper", "Lower", "Link")
    private val light = LightLabels("From left", "From right", "From above", "Low")

    private fun session(item: Item, second: Item? = null, pair: PairLabels? = null, held: LightLabels? = null) =
        ObjectA11yII(item, second, pair, held, requests::add, speech::add)

    @Test fun tagUsesNamedStatesAndKeepsEveryPart() {
        val ui = session(tag)
        val before = ui.show(Shown("s1"))!!.objects.single()
        assertEquals(listOf("Before", "After"), before.states.map { it.action.label })
        assertEquals(listOf(true, false), before.states.map { it.selected })
        assertTrue(before.states.last().action.activate())
        assertEquals(Request.Select("a", "s2"), requests.single())
        assertEquals(listOf("Before"), speech)
        ui.show(Shown("s1"))
        val after = ui.show(Shown("s2"))!!.objects.single()
        assertEquals(listOf("Before", "After"), speech)
        assertEquals(listOf(false, true), after.states.map { it.selected })
        assertEquals(listOf("Ring", "Edge", "Face"), before.parts.map { it.action.label })
        assertEquals(before.parts.map { it.action.label }, after.parts.map { it.action.label })
        assertTrue(after.parts.single { it.action.label == "Face" }.action.activate())
        assertEquals(Request.Pick("a", "p3"), requests.last())
    }

    @Test fun keyReadsOnlyTheSuppliedEntryThenSubmitsThePart() {
        val ui = session(key, held = light)
        val plain = ui.show(Shown())!!
        assertTrue(plain.objects.single().parts.all { it.readEntry == null })
        assertEquals(listOf("From left", "From right", "From above", "Low"), plain.lights.map { it.label })
        plain.lights.forEach { assertTrue(it.activate()) }
        assertEquals(Direction.entries.map { Request.SetLight(it) }, requests)
        val entries = mutableMapOf("p4" to "0 7")
        val bow = ui.show(Shown(entries = entries))!!.objects.single().parts.single { it.action.label == "Bow" }
        entries["p4"] = "different"
        assertTrue(bow.readEntry!!.invoke())
        assertEquals(listOf("0 7"), speech)
        assertTrue(bow.action.activate())
        assertEquals(Request.Pick("b", "p4"), requests.last())
    }

    @Test fun pairKeepsIdenticalHotspotNamesSeparateAndLinkIsASwitch() {
        val ui = session(key, key.copy(asset = "c"), labels)
        val pair = ui.show(Shown(), Shown(), true)!!
        assertEquals(listOf("Upper", "Lower"), pair.objects.map { it.position })
        assertTrue(pair.linkSwitch!!.selected)
        assertEquals("Link", pair.linkSwitch.action.label)
        assertTrue(pair.linkSwitch.action.activate())
        val unlinked = ui.show(Shown(), Shown(), false)!!
        assertFalse(unlinked.linkSwitch!!.selected)
        assertTrue(unlinked.linkSwitch.action.activate())
        assertEquals(listOf(Request.Link(false), Request.Link(true)), requests)
        val lower = unlinked.objects.single { it.position == "Lower" }
        assertTrue(lower.parts.single { it.action.label == "Tooth" }.action.activate())
        assertEquals(Request.Pick("c", "p5"), requests.last())
    }

    @Test fun keptViewUsesStableIdThroughRenameAndReordering() {
        val ui = session(key)
        val other = Named("v2", "Second")
        val view = ui.show(Shown(kept = listOf(Named("v1", "First"), other)))!!.objects.single().kept.first()
        assertFalse(view.rename(" "))
        assertFalse(view.rename("Second"))
        assertTrue(view.rename("Side"))
        val now = ui.show(Shown(kept = listOf(other, Named("v1", "Side"))))!!
        assertFalse(view.action.activate())
        assertTrue(now.objects.single().kept.single { it.action.label == "Side" }.action.activate())
        assertEquals(listOf(Request.Rename("b", "v1", "Side"), Request.Restore("b", "v1")), requests)
        assertTrue(speech.isEmpty())
    }

    @Test fun fixedLightAndStillsNeedNoViewerOrTouchCoordinates() {
        val source = parts.toMutableList()
        val ui = session(tag.copy(parts = source))
        source.clear()
        val still = ui.show(Shown("s1"))!!
        assertTrue(still.lights.isEmpty())
        assertNull(still.linkSwitch)
        val part = still.objects.single().parts.first().action
        assertTrue(part.activate())
        ui.close()
        assertFalse(part.activate())
        assertEquals(Request.Pick("a", "p1"), requests.single())
    }

    @Test fun invalidRebindRetiresBothSpeechAndPicks() {
        val ui = session(key)
        val bow = ui.show(Shown(entries = mapOf("p4" to "0 7")))!!.objects.single().parts.first()
        assertNull(ui.show(Shown(entries = mapOf("unknown" to "invalid"))))
        assertFalse(bow.readEntry!!.invoke())
        assertFalse(bow.action.activate())
        assertNull(ui.show(Shown(kept = List(7) { Named("v$it", "View $it") })))
        assertTrue(requests.isEmpty() && speech.isEmpty())
    }

    @Test fun closingDuringFirstAnnouncementRetiresThePair() {
        lateinit var ui: ObjectA11yII
        ui = ObjectA11yII(tag, tag.copy(asset = "d"), labels, send = requests::add) {
            speech.add(it)
            ui.close()
        }
        assertNull(ui.show(Shown("s1"), Shown("s2"), true))
        assertEquals(listOf("Before"), speech)
        assertTrue(requests.isEmpty())
    }

    @Test fun ambiguousOrUnboundControlsAreUnavailable() {
        assertNull(session(tag).show(Shown("unknown")))
        assertNull(session(key).show(Shown(), linked = true))
        assertNull(session(key, key, labels).show(Shown(), Shown(), true))
        assertNull(session(key.copy(parts = parts + Named("p1", "Other"))).show(Shown()))
        assertNull(session(key.copy(parts = parts + Named("p7", "Ring"))).show(Shown()))
        assertNull(session(key, held = light.copy(left = "")).show(Shown()))
        assertTrue(requests.isEmpty() && speech.isEmpty())
    }
}
