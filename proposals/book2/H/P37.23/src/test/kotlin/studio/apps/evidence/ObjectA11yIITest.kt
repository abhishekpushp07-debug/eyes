package studio.apps.evidence

import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.card.ObjectPinCard
import studio.apps.evidence.card.ObjectPinCard.Origin
import studio.apps.evidence.`object`.KeptViews
import studio.apps.evidence.`object`.ObjectA11yII
import studio.apps.evidence.`object`.ObjectA11yII.*
import studio.apps.evidence.`object`.ObjectPair
import studio.apps.evidence.`object`.StateSwitch
import studio.render.scene3d.api.ViewPose
import studio.render.scene3d.host.LightHandle
import studio.render.scene3d.host.LightStep.*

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

    private val entries = mapOf("s1" to mapOf("p3" to "0 4"), "s2" to mapOf("p3" to "0 7"))

    private fun viewer(item: Item = tag, live: Boolean = true, reduceMotion: Boolean = false): StateSwitch {
        val first = ViewPose(0f, 0f, 1f, "s1", 0f, 45f)
        val states = item.states.map {
            val pose = first.copy(state = it.id)
            StateSwitch.State(it.id, it.label, listOf(
                StateSwitch.Still("${it.id}-side", pose.copy(yaw = 90f)),
                StateSwitch.Still("${it.id}-front", pose),
            ))
        }
        return StateSwitch(item.asset, states, first, live, reduceMotion)
    }

    private fun controls(viewer: StateSwitch) = ObjectA11yII(tag, send = { request ->
        requests.add(request)
        if (request is Request.Select) {
            assertEquals(tag.asset, request.asset)
            assertTrue(viewer.select(request.state))
        }
    }, announce = speech::add)

    @Test fun wipeSpeaksOnlyTheConfirmedStateAndItsOwnEntry() {
        val viewer = viewer()
        val ui = controls(viewer)
        val before = ui.showState(viewer, entries)!!.objects.single()
        assertTrue(before.states.single { it.action.label == "After" }.action.activate())
        assertNotNull(viewer.frame(110L)!!.incoming)
        val midway = ui.showState(viewer, entries)!!.objects.single()
        assertEquals("Before", midway.states.single { it.selected }.action.label)
        assertFalse(before.states.last().action.activate())
        assertTrue(midway.parts.last().readEntry!!.invoke())
        assertEquals(listOf("Before", "0 4"), speech)
        viewer.useStills()
        assertEquals("s1-front", viewer.frame()!!.shown.still)
        val still = ui.showState(viewer, entries)!!.objects.single()
        assertFalse(midway.parts.last().readEntry!!.invoke())
        assertFalse(midway.parts.last().action.activate())
        assertEquals("s2-front", viewer.frame(220L)!!.shown.still)
        val after = ui.showState(viewer, entries)!!.objects.single()
        assertEquals("After", after.states.single { it.selected }.action.label)
        assertEquals(before.parts.map { it.action.label }, after.parts.map { it.action.label })
        assertFalse(still.states.last().action.activate())
        val face = after.parts.single { it.action.label == "Face" }
        assertTrue(face.readEntry!!.invoke())
        assertTrue(face.action.activate())
        assertEquals(listOf("Before", "0 4", "After", "0 7"), speech)
        assertEquals(listOf(Request.Select("a", "s2"), Request.Pick("a", "p3")), requests)
    }

    @Test fun reducedMotionStillsSwitchBothWaysByNameWithTheSameAnswer() {
        val viewer = viewer(live = false, reduceMotion = true)
        val ui = controls(viewer)
        fun shown() = ui.showState(viewer)!!.objects.single()
        val first = shown()
        assertTrue(first.parts.last().action.activate())
        assertTrue(first.states.single { it.action.label == "After" }.action.activate())
        assertEquals("s2-front", viewer.frame()!!.shown.still)
        val second = shown()
        assertTrue(second.parts.last().action.activate())
        assertTrue(second.states.single { it.action.label == "Before" }.action.activate())
        assertEquals("s1-front", viewer.frame()!!.shown.still)
        assertEquals("Before", shown().states.single { it.selected }.action.label)
        assertEquals(listOf("Before", "After", "Before"), speech)
        assertEquals(List(2) { Request.Pick("a", "p3") }, requests.filterIsInstance<Request.Pick>())
    }

    @Test fun wrongObjectReorderedChoicesAndClosedViewerRetireActionsWithoutSpeaking() {
        val ui = session(tag)
        val current = viewer()
        val other = viewer(tag.copy(asset = "other"))
        val reordered = viewer(tag.copy(states = tag.states.reversed()))
        for (invalid in listOf(other, reordered, current)) {
            val old = ui.showState(current, entries)!!.objects.single()
            if (invalid === current) current.close()
            assertNull(ui.showState(invalid, entries))
            assertFalse(old.states.last().action.activate())
            assertFalse(old.parts.last().readEntry!!.invoke())
            assertFalse(old.parts.last().action.activate())
        }
        assertEquals(List(3) { "Before" }, speech)
        assertTrue(requests.isEmpty())
    }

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
        val order = listOf(Direction.Left, Direction.Right, Direction.Above, Direction.Low)
        assertEquals(order.map { Request.SetLight(it) }, requests)
        val entries = mutableMapOf("p4" to "0 7")
        val bow = ui.show(Shown(entries = entries))!!.objects.single().parts.single { it.action.label == "Bow" }
        entries["p4"] = "different"
        assertTrue(bow.readEntry!!.invoke())
        assertEquals(listOf("0 7"), speech)
        assertTrue(bow.action.activate())
        assertEquals(Request.Pick("b", "p4"), requests.last())
    }

    @Test fun heldLightRejectsNamesThatDifferOnlyByOuterWhitespace() {
        val ambiguous = light.copy(right = " From left\t")
        assertNull(session(key, held = ambiguous).show(Shown()))
        val valid = session(key, held = light.copy(low = " Low ")).show(Shown())!!
        assertTrue(valid.lights.single { it.label == "Low" }.activate())
        assertEquals(listOf(Request.SetLight(Direction.Low)), requests)
        assertTrue(speech.isEmpty())
    }

    private fun stepped(item: Item, handle: LightHandle?, viewer: StateSwitch? = null) =
        ObjectA11yII(item, light = handle?.let { light }, send = { request ->
            if (request is Request.SetLight) {
                checkNotNull(handle).step(request.step(
                    counterclockwise = COUNTERCLOCKWISE, clockwise = CLOCKWISE, raise = RAISE, lower = LOWER,
                ))
            } else {
                requests.add(request)
                if (request is Request.Select) assertTrue(checkNotNull(viewer).select(request.state))
            }
        }, announce = speech::add)

    @Test fun namedStepsWrapClampAndRetireWithoutExtraFrames() {
        var dirty = 0
        val handle = LightHandle.create(true, "Light", 5.0, 78.0) { dirty++ }!!
        val ui = stepped(key, handle)
        val screen = ui.show(Shown())!!
        fun step(label: String, azimuth: Float, elevation: Double, frames: Int) {
            assertTrue(screen.lights.single { it.label == label }.activate())
            assertEquals(azimuth, handle.key.azimuth, 0f)
            assertEquals(elevation, handle.key.elevation, 0.0)
            assertEquals(frames, dirty)
        }
        step("From left", 350f, 78.0, 1)
        step("From right", 5f, 78.0, 2)
        step("From above", 5f, 80.0, 3)
        step("From above", 5f, 80.0, 3)
        step("Low", 5f, 75.0, 4)
        ui.close()
        screen.lights.forEach { assertFalse(it.activate()) }
        assertEquals(4, dirty)
        assertTrue(requests.isEmpty() && speech.isEmpty())
    }

    private val start = ViewPose(42f, 12f, 1.5f, "s1", 90f, 10f)

    private fun heldViewer(item: Item = tag): StateSwitch {
        val states = item.states.map { choice ->
            val yaw = when (choice.id) {
                "s1" -> start.yaw
                "s2" -> 73f
                else -> 118f
            }
            val pose = start.copy(state = choice.id, yaw = yaw)
            StateSwitch.State(choice.id, choice.label, listOf(
                StateSwitch.Still("home", pose),
                StateSwitch.Still("rake", pose.copy(lightElevation = 5f)),
                StateSwitch.Still("side", pose.copy(lightAzimuth = 105f, lightElevation = 5f)),
            ))
        }
        return StateSwitch(item.asset, states, start, live = true)
    }

    private var dirty = 0

    private fun heldControls(viewer: StateSwitch, item: Item = tag): ObjectA11yII {
        lateinit var ui: ObjectA11yII
        lateinit var handle: LightHandle
        handle = LightHandle.create(true, "Light", 90.0, 10.0) {
            dirty++
            assertTrue(ui.queueLight(viewer, handle.key.azimuth, handle.key.elevation.toFloat()))
        }!!
        ui = stepped(item, handle, viewer)
        return ui
    }

    @Test fun lossAndSettlementRetireOldControlsBeforeRebindingWithoutDroppingFocusOrLight() {
        val viewer = heldViewer()
        val ui = heldControls(viewer)
        val live = ui.showState(viewer, entries)!!
        val face = List(3) { live.nextPart()!! }.last()
        assertEquals("Face", face.action.label)
        assertTrue(live.objects.single().states.last().action.activate())
        assertEquals(.5f, ui.prepareFrame(viewer, 110)!!.fraction)
        assertTrue(live.lights.last().activate())
        assertTrue(face.readEntry!!.invoke())
        speech.clear()
        viewer.useStills()
        assertFalse(face.readEntry.invoke())
        assertFalse(face.action.activate())
        assertFalse(live.lights.first().activate())
        assertFalse(live.objects.single().states.first().action.activate())
        assertNull(live.previousPart())
        val still = ui.showState(viewer, entries)!!
        assertTrue(speech.isEmpty())
        val focused = still.focusedPart()!!
        assertEquals("Face", focused.action.label)
        assertTrue(focused.readEntry!!.invoke())
        val settled = ui.prepareFrame(viewer, 220)!!.shown
        assertEquals("rake", settled.still)
        assertFalse(focused.readEntry.invoke())
        assertFalse(focused.action.activate())
        val after = ui.showState(viewer, entries)!!.focusedPart()!!
        assertTrue(after.readEntry!!.invoke())
        assertTrue(after.action.activate())
        assertEquals(listOf("0 4", "After", "0 7"), speech)
        assertEquals(listOf(Request.Select("a", "s2"), Request.Pick("a", "p3")), requests)
        assertEquals(1, dirty)
    }

    @Test fun fallbackDuringStateAnnouncementCannotPublishLiveWords() {
        val viewer = viewer()
        val ui = ObjectA11yII(tag, send = requests::add) {
            speech.add(it)
            viewer.useStills()
        }
        assertNull(ui.showState(viewer, entries))
        val still = ui.showState(viewer)!!
        val face = still.objects.single().parts.last()
        assertNull(face.readEntry)
        assertTrue(face.action.activate())
        assertEquals(listOf("Before"), speech)
        assertEquals(listOf(Request.Pick("a", "p3")), requests)
    }

    @Test fun sameStillIdInAnotherStateCannotReuseThePreviousEntry() {
        val viewer = heldViewer()
        viewer.useStills()
        val ui = controls(viewer)
        val first = ui.showState(viewer, entries)!!.objects.single()
        assertEquals("home", viewer.frame()!!.shown.still)
        assertTrue(first.states.last().action.activate())
        assertEquals("home", ui.prepareFrame(viewer, 220)!!.shown.still)
        assertFalse(first.parts.last().readEntry!!.invoke())
        val second = ui.showState(viewer, entries)!!.objects.single()
        assertTrue(second.parts.last().readEntry!!.invoke())
        assertEquals(listOf("Before", "After", "0 7"), speech)
    }

    @Test fun steppedLightFindsTheMatchingStillAndKeepsSpeechAndPicksOnTheShownState() {
        val viewer = heldViewer()
        val ui = heldControls(viewer)
        val live = ui.showState(viewer, entries)!!
        assertTrue(live.lights.single { it.label == "Low" }.activate())
        assertEquals(start.copy(lightElevation = 5f), ui.prepareFrame(viewer)!!.shown.pose)
        viewer.useStills()
        val still = ui.showState(viewer, entries)!!
        assertEquals("rake", viewer.frame()!!.shown.still)
        live.lights.forEach { assertFalse(it.activate()) }
        assertTrue(still.lights.single { it.label == "Low" }.activate())
        assertEquals(1, dirty)
        assertTrue(still.lights.single { it.label == "From above" }.activate())
        assertEquals(StateSwitch.Layer(start, "home"), ui.prepareFrame(viewer)!!.shown)
        assertEquals(2, dirty)
        val home = ui.showState(viewer, entries)!!
        val face = home.objects.single().parts.single { it.action.label == "Face" }
        assertTrue(face.readEntry!!.invoke())
        assertTrue(face.action.activate())
        assertEquals(listOf("Before", "0 4"), speech)
        assertEquals(listOf(Request.Pick("a", "p3")), requests)
    }

    @Test fun latestLightDuringWipeSurvivesLossAndUsesTheNewStatesOwnCamera() {
        val viewer = heldViewer()
        val ui = heldControls(viewer)
        val live = ui.showState(viewer, entries)!!
        assertTrue(live.objects.single().states.single { it.action.label == "After" }.action.activate())
        val mid = ui.prepareFrame(viewer, 110)!!
        assertEquals(.5f, mid.fraction)
        assertTrue(live.lights.single { it.label == "Low" }.activate())
        assertTrue(live.lights.single { it.label == "From right" }.activate())
        assertSame(mid, ui.prepareFrame(viewer))
        viewer.useStills()
        val fallback = ui.prepareFrame(viewer)!!
        assertEquals(.5f, fallback.fraction)
        assertEquals(StateSwitch.Layer(start, "home"), fallback.shown)
        assertEquals("home", fallback.incoming!!.still)
        val still = ui.showState(viewer, entries)!!
        assertFalse(live.lights.first().activate())
        assertTrue(still.objects.single().parts.last().readEntry!!.invoke())
        assertEquals(listOf("Before", "0 4"), speech)
        assertSame(fallback.shown, ui.prepareFrame(viewer, 219)!!.shown)
        val settled = ui.prepareFrame(viewer, 220)!!
        val expected = start.copy(state = "s2", yaw = 73f, lightAzimuth = 105f, lightElevation = 5f)
        assertEquals(StateSwitch.Layer(expected, "side"), settled.shown)
        assertSame(settled, ui.prepareFrame(viewer))
        assertEquals(listOf("Before", "0 4"), speech)
        val after = ui.showState(viewer, entries)!!.objects.single()
        assertFalse(still.lights.last().activate())
        assertFalse(still.objects.single().parts.last().readEntry!!.invoke())
        assertEquals("After", after.states.single { it.selected }.action.label)
        assertTrue(after.parts.last().readEntry!!.invoke())
        assertTrue(after.parts.last().action.activate())
        assertEquals(listOf("Before", "0 4", "After", "0 7"), speech)
        assertEquals(listOf(Request.Select("a", "s2"), Request.Pick("a", "p3")), requests)
        assertEquals(2, dirty)
    }

    @Test fun replacementSelectionAppliesQueuedLightOnlyToTheFinalStillAndSpeaksOnlyItsEntry() {
        val item = tag.copy(states = tag.states + Named("s3", "Later"))
        val words = entries + ("s3" to mapOf("p3" to "0 9"))
        val viewer = heldViewer(item)
        val ui = heldControls(viewer, item)
        val live = ui.showState(viewer, words)!!
        assertTrue(live.objects.single().states.single { it.action.label == "After" }.action.activate())
        assertEquals(.5f, ui.prepareFrame(viewer, 110)!!.fraction)
        assertTrue(live.lights.single { it.label == "Low" }.activate())
        assertTrue(live.objects.single().states.single { it.action.label == "Later" }.action.activate())
        viewer.useStills()
        val replacement = ui.prepareFrame(viewer)!!
        assertEquals(0f, replacement.fraction)
        assertEquals(StateSwitch.Layer(start, "home"), replacement.shown)
        assertEquals("s3", replacement.incoming!!.pose.state)
        val still = ui.showState(viewer, words)!!
        assertFalse(live.lights.first().activate())
        assertTrue(still.objects.single().parts.last().readEntry!!.invoke())
        assertEquals("home", ui.prepareFrame(viewer, 219)!!.incoming!!.still)
        val settled = ui.prepareFrame(viewer, 220)!!
        val expected = start.copy(state = "s3", yaw = 118f, lightElevation = 5f)
        assertEquals(StateSwitch.Layer(expected, "rake"), settled.shown)
        assertSame(settled, ui.prepareFrame(viewer))
        val group = ui.showState(viewer, words)!!.objects.single()
        assertEquals("Later", group.states.single { it.selected }.action.label)
        assertTrue(group.parts.last().readEntry!!.invoke())
        assertTrue(group.parts.last().action.activate())
        assertEquals(listOf("Before", "0 4", "Later", "0 9"), speech)
        assertEquals(listOf(Request.Select("a", "s2"), Request.Select("a", "s3"), Request.Pick("a", "p3")), requests)
        assertEquals(1, dirty)
    }

    @Test fun reselectingTheShownStateCancelsTheWipeButKeepsTheLatestLight() {
        val viewer = heldViewer()
        val ui = heldControls(viewer)
        val screen = ui.showState(viewer, entries)!!
        val choices = screen.objects.single().states
        assertTrue(choices.last().action.activate())
        assertNotNull(ui.prepareFrame(viewer, 219)!!.incoming)
        assertTrue(screen.lights.single { it.label == "Low" }.activate())
        assertTrue(screen.lights.single { it.label == "From right" }.activate())
        assertTrue(choices.first().action.activate())
        val settled = ui.prepareFrame(viewer)!!
        assertNull(settled.incoming)
        assertEquals(start.copy(lightAzimuth = 105f, lightElevation = 5f), settled.shown.pose)
        assertSame(settled, ui.prepareFrame(viewer, 220))
        val group = ui.showState(viewer, entries)!!.objects.single()
        assertTrue(group.states.first().selected)
        assertTrue(group.parts.last().readEntry!!.invoke())
        assertEquals(listOf("Before", "0 4"), speech)
        assertEquals(2, dirty)
    }

    @Test fun cancelledScrubUsesLatestStillLightOnTheOriginalState() {
        val viewer = heldViewer()
        val ui = heldControls(viewer)
        val live = ui.showState(viewer, entries)!!
        assertTrue(viewer.scrub("s2", .75f))
        assertTrue(live.lights.last().activate())
        viewer.useStills()
        val still = ui.showState(viewer, entries)!!
        assertTrue(still.lights.single { it.label == "From right" }.activate())
        assertFalse(ui.queueLight(viewer, Float.NaN, 5f))
        assertFalse(ui.queueLight(viewer, 90f, 81f))
        assertEquals(.75f, ui.prepareFrame(viewer, 500)!!.fraction)
        viewer.release(false)
        val expected = start.copy(lightAzimuth = 105f, lightElevation = 5f)
        assertEquals(StateSwitch.Layer(expected, "side"), ui.prepareFrame(viewer)!!.shown)
        val group = ui.showState(viewer, entries)!!.objects.single()
        assertTrue(group.states.first().selected)
        assertTrue(group.parts.last().readEntry!!.invoke())
        assertEquals(listOf("Before", "0 4"), speech)
        assertTrue(requests.isEmpty())
    }

    @Test fun replacingClosingOrLeavingTheSwitchDropsUndrawnLightAndStaleActions() {
        val viewer = heldViewer()
        val other = heldViewer()
        val ui = heldControls(viewer)
        for (leave in listOf<() -> Unit>({ ui.showState(other) }, { ui.close() }, { ui.show(Shown("s1")) })) {
            val screen = ui.showState(viewer, entries)!!
            assertTrue(viewer.scrub("s2", .5f))
            assertTrue(screen.lights.first().activate())
            leave()
            assertFalse(screen.lights.last().activate())
            assertFalse(screen.objects.single().parts.last().readEntry!!.invoke())
            assertFalse(ui.queueLight(viewer, 90f, 5f))
            assertNull(ui.prepareFrame(viewer))
            viewer.release(false)
            assertNotNull(ui.showState(viewer, entries))
            assertEquals(start, ui.prepareFrame(viewer)!!.shown.pose)
        }
        assertEquals(3, dirty)
        assertTrue(requests.isEmpty())
    }

    @Test fun replacementSwitchKeepsItsOwnQueuedLightWhenTheOldViewerCloses() {
        val old = heldViewer()
        val next = heldViewer()
        val ui = session(tag, held = light)
        val stale = ui.showState(old, entries)!!
        assertTrue(old.select("s2"))
        assertTrue(ui.queueLight(old, 90f, 5f))
        val current = ui.showState(next, entries)!!
        assertEquals(start, ui.prepareFrame(next)!!.shown.pose)
        assertTrue(next.select("s2"))
        assertTrue(ui.queueLight(next, 105f, 5f))
        old.close()
        assertNull(ui.prepareFrame(old, 220))
        assertFalse(ui.queueLight(old, 90f, 5f))
        assertFalse(stale.lights.last().activate())
        assertFalse(stale.objects.single().parts.last().readEntry!!.invoke())
        assertTrue(current.objects.single().parts.last().readEntry!!.invoke())
        next.useStills()
        val expected = start.copy(state = "s2", yaw = 73f, lightAzimuth = 105f, lightElevation = 5f)
        assertEquals(StateSwitch.Layer(expected, "side"), ui.prepareFrame(next, 220)!!.shown)
        assertEquals(listOf("Before", "0 4"), speech)
        assertTrue(requests.isEmpty())
    }

    @Test fun closingBoundSwitchWithQueuedLightRetiresControlsBeforeTheReplacementBinds() {
        val old = heldViewer()
        val ui = session(tag, held = light)
        val stale = ui.showState(old, entries)!!
        assertTrue(old.select("s2"))
        assertTrue(ui.queueLight(old, 90f, 5f))
        old.close()
        assertFalse(stale.objects.single().parts.last().readEntry!!.invoke())
        assertFalse(stale.lights.last().activate())
        assertFalse(stale.objects.single().parts.last().action.activate())
        assertFalse(stale.objects.single().states.last().action.activate())
        assertNull(ui.prepareFrame(old, 220))
        val next = heldViewer()
        assertNotNull(ui.showState(next, entries))
        assertEquals(start, ui.prepareFrame(next)!!.shown.pose)
        assertEquals(listOf("Before", "Before"), speech)
        assertTrue(requests.isEmpty())
    }

    @Test fun firstFrameOrLightCallbackAfterViewerCloseResetsTheAnnouncementBeforeRebinding() {
        val ui = session(tag, held = light)
        var viewer = heldViewer()
        var current = ui.showState(viewer, entries)!!
        for (frameFirst in listOf(true, false)) {
            assertTrue(ui.queueLight(viewer, 90f, 5f))
            viewer.close()
            if (frameFirst) assertNull(ui.prepareFrame(viewer, 220))
            else assertFalse(ui.queueLight(viewer, 105f, 5f))
            val stale = current
            viewer = heldViewer()
            current = ui.showState(viewer, entries)!!
            assertFalse(stale.objects.single().parts.last().readEntry!!.invoke())
            assertEquals(start, ui.prepareFrame(viewer)!!.shown.pose)
        }
        assertEquals(List(3) { "Before" }, speech)
        assertTrue(requests.isEmpty())
    }

    @Test fun fixedOrUnusableHandleLeavesThePartListAvailableWithoutLightActions() {
        for (handle in listOf(
            LightHandle.create(false, "Light", 90.0, 45.0) { fail() },
            LightHandle.create(true, "Light", 90.0, 90.0) { fail() },
        )) {
            val still = stepped(key, handle).show(Shown())!!
            assertTrue(still.lights.isEmpty())
            assertTrue(still.objects.single().parts.first().action.activate())
        }
        assertEquals(List(2) { Request.Pick("b", "p4") }, requests)
    }

    @Test fun heldLightMovesBothUnlinkedObjectsAndSurvivesFallbackWithoutStaleActions() {
        // Preset angles belong to the fake host. The controls send only directions.
        val poses = mapOf(
            Direction.Left to ViewPose(0f, 0f, 1f, null, 270f, 40f),
            Direction.Right to ViewPose(0f, 0f, 1f, null, 90f, 40f),
            Direction.Above to ViewPose(0f, 0f, 1f, null, 0f, 80f),
            Direction.Low to ViewPose(0f, 0f, 1f, null, 90f, 5f),
        )
        fun item(id: String) = ObjectPair.Item(
            id, 1.0, poses.getValue(Direction.Above),
            poses.map { (side, pose) -> ObjectPair.Still("$id-$side", pose) }, 1L,
        )
        val viewer = ObjectPair.BufferViewer({ 0L }, { _, _ -> ObjectPair.Growth(1, 0) }) { _, _, _, _ -> true }
        ObjectPair(item("b"), item("c"), ObjectPair.Tier.Reference, viewer).use { pair ->
            val ui = ObjectA11yII(key, key.copy(asset = "c"), labels, light, send = { request ->
                when (request) {
                    is Request.Link -> pair.linked = request.enabled
                    is Request.SetLight -> {
                        requests.add(request)
                        val pose = poses.getValue(request.direction)
                        pair.light(pose.lightAzimuth, pose.lightElevation)
                    }
                    else -> error("Unexpected action")
                }
            }, announce = speech::add)
            fun bind() = ui.show(Shown(), Shown(), pair.linked)!!
            fun checkFrames(direction: Direction, live: Boolean) {
                val frames = pair.frames(100.0)
                assertEquals(listOf("b", "c"), frames.map { it.asset })
                for (frame in frames) {
                    assertEquals(poses.getValue(direction), frame.pose)
                    assertEquals(live, frame.live)
                    assertEquals(if (live) null else "${frame.asset}-$direction", frame.still)
                }
            }
            assertTrue(bind().linkSwitch!!.action.activate())
            assertFalse(pair.linked)
            val live = bind()
            checkFrames(Direction.Above, true)
            assertTrue(live.lights.single { it.label == "From right" }.activate())
            checkFrames(Direction.Right, true)
            pair.useStills()
            val stills = bind()
            live.lights.forEach { assertFalse(it.activate()) }
            checkFrames(Direction.Right, false)
            assertTrue(stills.lights.single { it.label == "Low" }.activate())
            checkFrames(Direction.Low, false)
            assertTrue(bind().lights.single { it.label == "From left" }.activate())
            checkFrames(Direction.Left, false)
            val last = bind()
            assertTrue(last.lights.single { it.label == "From above" }.activate())
            checkFrames(Direction.Above, false)
            ui.close()
            last.lights.forEach { assertFalse(it.activate()) }
            val order = listOf(Direction.Right, Direction.Low, Direction.Left, Direction.Above)
            assertEquals(order.map { Request.SetLight(it) }, requests)
            assertTrue(speech.isEmpty())
        }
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

    @Test fun namedViewRestoresTheRightStateInStillsAfterAnEarlierViewIsRemoved() {
        val views = KeptViews(1, mapOf("s1" to 1, "s2" to 2), "Full")
        val first = ViewPose(0f, 0f, 1f, "s1", 0f, 0f)
        val second = first.copy(state = "s2")
        assertNull(views.keep(7, first))
        assertNull(views.keep(7, second))
        val names = mutableListOf(Named("v1", "First"), Named("v2", "Second"))
        val stills = listOf(KeptViews.Still("front", first), KeptViews.Still("side", second.copy(yaw = 45f)))
        val opened = mutableListOf<KeptViews.Still>()
        val ui = ObjectA11yII(tag, send = { request ->
            when (request) {
                is Request.Rename -> {
                    assertEquals(tag.asset, request.asset)
                    val index = names.indexOfFirst { it.id == request.view }
                    names[index] = names[index].copy(label = request.name)
                }
                is Request.Restore -> {
                    assertEquals(tag.asset, request.asset)
                    val index = names.indexOfFirst { it.id == request.view }
                    assertTrue(views.restoreStill(7, index, stills, opened::add))
                }
                else -> error("Unexpected action")
            }
        }, announce = speech::add)
        val old = ui.show(Shown("s1", kept = names))!!.objects.single().kept.last()
        assertTrue(old.rename("Side"))
        assertTrue(views.remove(7, 0))
        names.removeAt(0)
        val current = ui.show(Shown("s1", kept = names))!!.objects.single().kept.single()
        assertFalse(old.rename("Stale"))
        assertFalse(old.action.activate())
        assertEquals("Side", current.action.label)
        assertTrue(current.action.activate())
        assertEquals(listOf("Before"), speech)
        assertEquals("side", opened.single().id)
        val restored = ui.show(Shown(opened.single().pose.state, kept = names))!!.objects.single()
        assertEquals("After", restored.states.single { it.selected }.action.label)
        assertEquals(listOf("Before", "After"), speech)
    }

    @Test fun lowerPartKeepsItsWordsAndAnswerLiveOnStillsAndAfterRendererLoss() {
        val pose = ViewPose(0f, 0f, 1f, null, 0f, 0f)
        fun item(id: String) = ObjectPair.Item(id, 1.0, pose, listOf(ObjectPair.Still(id, pose)), 1L)
        for ((tier, loss) in listOf(
            ObjectPair.Tier.Reference to false,
            ObjectPair.Tier.Floor to false,
            ObjectPair.Tier.Reference to true,
        )) {
            val viewer = ObjectPair.BufferViewer({ 0L }, { _, _ -> ObjectPair.Growth(1, 0) }) { _, _, _, _ -> true }
            ObjectPair(item("b"), item("c"), tier, viewer).use { pair ->
                val answers = mutableListOf<Pair<String, String>>()
                val words = mutableListOf<String>()
                val ui = ObjectA11yII(key, key.copy(asset = "c"), labels, send = { request ->
                    when (request) {
                        is Request.Link -> pair.linked = request.enabled
                        is Request.Pick -> {
                            val side = if (request.asset == "c") ObjectPair.Side.Lower else ObjectPair.Side.Upper
                            pair.pick(side, 100.0, { request.hotspot }) { asset, part -> answers.add(asset to part) }
                        }
                        else -> error("Unexpected action")
                    }
                }, announce = words::add)
                fun bind(live: Boolean): Screen {
                    val rows = pair.frames(100.0).map { frame ->
                        assertEquals(live, frame.live)
                        if (!live) assertEquals(frame.asset, frame.still)
                        Shown(entries = mapOf("p4" to if (frame.asset == "c") "0 7" else "0 4"))
                    }
                    return ui.show(rows.first(), rows.last(), pair.linked)!!
                }
                val live = tier == ObjectPair.Tier.Reference
                val original = bind(live)
                val old = original.objects.last().parts.first()
                assertTrue(original.linkSwitch!!.action.activate())
                assertFalse(pair.linked)
                if (loss) pair.useStills()
                val unlinked = bind(live && !loss)
                assertFalse(unlinked.linkSwitch!!.selected)
                assertFalse(old.readEntry!!.invoke())
                assertFalse(old.action.activate())
                val lower = unlinked.objects.single { it.position == "Lower" }
                val bow = lower.parts.single { it.action.label == "Bow" }
                assertTrue(bow.readEntry!!.invoke())
                assertTrue(bow.action.activate())
                assertEquals(listOf("0 7"), words)
                assertEquals(listOf("c" to "p4"), answers)
            }
        }
    }

    private fun stillPair(): ObjectPair {
        val pose = ViewPose(0f, 0f, 1f, null, 0f, 45f)
        fun item(asset: String) = ObjectPair.Item(
            asset, 1.0, pose, listOf(
                ObjectPair.Still("one", pose),
                ObjectPair.Still("two", pose.copy(lightElevation = 5f)),
            ), null,
        )
        val slots = ObjectPair.BufferViewer({ throw AssertionError("measure") }, { _, _ ->
            throw AssertionError("quote")
        }) { _, _, _, _ ->
            throw AssertionError("load")
        }
        return ObjectPair(item("b"), item("c"), ObjectPair.Tier.Floor, slots)
    }

    private val bound = mapOf(
        StillKey("b", null, "one") to Shown(entries = mapOf("p4" to "1 0")),
        StillKey("c", null, "one") to Shown(entries = mapOf("p4" to "2 0")),
        StillKey("b", null, "two") to Shown(entries = mapOf("p4" to "1 1")),
        StillKey("c", null, "two") to Shown(entries = mapOf("p4" to "2 1")),
    )

    @Test fun readerCrossesThePairBothWaysAndKeepsTheLowerPartThroughFallbackAndRelighting() {
        stillPair().use { pair ->
            val ui = ObjectA11yII(key, key.copy(asset = "c"), labels, light, send = { request ->
                when (request) {
                    is Request.Link -> pair.linked = request.enabled
                    is Request.SetLight -> {
                        assertEquals(Direction.Low, request.direction)
                        pair.light(0f, 5f)
                    }
                    is Request.Pick -> {
                        val side = if (request.asset == "c") ObjectPair.Side.Lower else ObjectPair.Side.Upper
                        pair.pick(side, 100.0, { request.hotspot }) { asset, part ->
                            requests.add(Request.Pick(asset, part))
                        }
                    }
                    else -> error("Unexpected action")
                }
            }, announce = speech::add)
            fun shown() = ui.showPairStills(pair.frames(100.0), pair.linked, bound)!!
            val screen = shown()
            assertNull(screen.focusedPart())
            assertNull(screen.previousPart())
            assertEquals("Bow", screen.nextPart()!!.action.label)
            assertNull(screen.previousPart())
            assertTrue(screen.focusedPart()!!.readEntry!!.invoke())
            assertEquals(listOf("Upper", "Key", "Bow", "1 0"), speech)
            speech.clear()
            assertEquals(listOf("Tooth", "Tip", "Bow"), List(3) { screen.nextPart()!!.action.label })
            val old = screen.focusedPart()!!
            assertTrue(old.readEntry!!.invoke())
            assertEquals(listOf("Lower", "Key", "Bow", "2 0"), speech.takeLast(4))
            assertTrue(screen.linkSwitch!!.action.activate())
            pair.useStills()
            val fallback = shown()
            assertFalse(fallback.linkSwitch!!.selected)
            assertTrue(fallback.lights.single { it.label == "Low" }.activate())
            val low = shown()
            speech.clear()
            assertNull(screen.nextPart())
            assertNull(fallback.previousPart())
            assertNull(fallback.focusedPart())
            assertFalse(old.action.activate())
            assertFalse(old.readEntry.invoke())
            assertTrue(speech.isEmpty() && requests.isEmpty())
            val current = low.focusedPart()!!
            assertTrue(current.readEntry!!.invoke())
            assertEquals(listOf("2 1"), speech)
            assertTrue(current.action.activate())
            assertEquals(listOf(Request.Pick("c", "p4")), requests)
            assertEquals("Tip", low.previousPart()!!.action.label)
            assertEquals(listOf("Upper", "Key", "Tip"), speech.takeLast(3))
            assertEquals(listOf("Bow", "Tooth", "Tip"), List(3) { low.nextPart()!!.action.label })
            assertNull(low.nextPart())
            assertEquals("Tip", low.focusedPart()!!.action.label)
            ui.close()
            assertNull(low.previousPart())
            assertFalse(current.action.activate())
        }
    }

    @Test fun invalidOrUnboundPairRetiresFocusWordsAndPicksUntilAValidDisplay() {
        val ui = session(key, key.copy(asset = "c"), labels)
        stillPair().use { pair ->
            val frames = pair.frames(100.0)
            val upper = frames.first()
            val lower = frames.last()
            for (invalid in listOf(
                frames.reversed(), frames.take(1), frames + lower,
                listOf(upper, lower.copy(live = true)), listOf(upper, lower.copy(still = null)),
                listOf(upper, lower.copy(still = "missing")), listOf(upper, lower.copy(spanPx = Double.NaN)),
                listOf(upper, lower.copy(spanPx = 0.0)), listOf(upper, lower.copy(pose = lower.pose.copy(state = "s"))),
            )) {
                val old = ui.showPairStills(frames, true, bound)!!
                assertNull(old.focusedPart())
                val first = old.nextPart()!!
                speech.clear()
                assertNull(ui.showPairStills(invalid, true, bound))
                assertNull(old.nextPart())
                assertFalse(first.readEntry!!.invoke())
                assertFalse(first.action.activate())
                assertFalse(old.linkSwitch!!.action.activate())
                assertTrue(speech.isEmpty() && requests.isEmpty())
            }
            pair.close()
            assertNull(ui.showPairStills(pair.frames(100.0), true, bound))
        }
    }

    @Test fun leavingDuringPositionAnnouncementCannotSpeakOrSelectTheRemainingPart() {
        lateinit var ui: ObjectA11yII
        ui = ObjectA11yII(key, key.copy(asset = "c"), labels, send = requests::add) {
            speech.add(it)
            ui.close()
        }
        stillPair().use { pair ->
            val screen = ui.showPairStills(pair.frames(100.0), true, bound)!!
            assertNull(screen.nextPart())
            assertNull(screen.focusedPart())
            assertEquals(listOf("Upper"), speech)
            assertTrue(requests.isEmpty())
        }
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

    @Test fun itemLostAtDetailStillOffersTheCorrectPartsAndWords() {
        val ui = session(tag)
        val opening = Origin("pin", "s1", "shared")
        val available = mutableSetOf(opening, opening.copy(pin = "other"))
        lateinit var group: Group
        val host = object : ObjectPinCard.Host {
            override val canTurn = true
            override fun itemAvailable(origin: Origin) = origin in available
            override fun detail(origin: Origin, view: () -> Unit) {
                assertEquals(opening, origin)
                viewAction = view
            }
            lateinit var viewAction: () -> Unit
            override fun tryViewer(origin: Origin): Boolean = error("Unavailable item started a viewer")
            override fun stills(origin: Origin) {
                assertEquals(opening, origin)
                group = ui.show(Shown(origin.state, mapOf("p3" to "0 4")))!!.objects.single()
            }
        }
        val cards = ObjectPinCard({ it }, host)
        val states = listOf(
            ObjectPinCard.State("s1", listOf("shared", "side")),
            ObjectPinCard.State("s2", listOf("next", "back")),
        )
        val card = cards.bind("pin", states)!!
        val other = cards.bind("other", states)!!
        assertTrue(card.showTurnGlyph)
        card.open()
        available.remove(opening)
        assertFalse(card.showTurnGlyph)
        assertTrue(other.showTurnGlyph)
        host.viewAction()
        assertEquals(listOf("Ring", "Edge", "Face"), group.parts.map { it.action.label })
        val face = group.parts.single { it.action.label == "Face" }
        assertTrue(face.readEntry!!.invoke())
        assertTrue(face.action.activate())
        assertEquals(listOf("Before", "0 4"), speech)
        assertEquals(listOf(Request.Pick("a", "p3")), requests)
    }

    @Test fun sameStateFallbackRetiresLiveActionsWithoutRepeatingTheState() {
        val ui = session(tag)
        val live = ui.show(Shown("s1", mapOf("p3" to "0 4")))!!.objects.single()
        val still = ui.show(Shown("s1"))!!.objects.single()
        assertEquals(live.parts.map { it.action.label }, still.parts.map { it.action.label })
        assertFalse(live.parts.last().readEntry!!.invoke())
        assertFalse(live.parts.last().action.activate())
        assertNull(still.parts.last().readEntry)
        assertTrue(still.parts.last().action.activate())
        assertEquals(listOf("Before"), speech)
        assertEquals(listOf(Request.Pick("a", "p3")), requests)
    }

    @Test fun returningFromUnavailableDetailAnnouncesTheStateAgain() {
        val ui = session(tag)
        val old = ui.show(Shown("s1"))!!.objects.single()
        assertNull(ui.show(Shown("unknown")))
        assertFalse(old.states.last().action.activate())
        val recovered = ui.show(Shown("s1"))!!.objects.single()
        assertTrue(recovered.states.first().selected)
        assertEquals(listOf("Before", "Before"), speech)
        assertTrue(requests.isEmpty())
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
