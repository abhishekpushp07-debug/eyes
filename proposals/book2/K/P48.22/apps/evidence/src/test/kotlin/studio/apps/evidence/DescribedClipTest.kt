package studio.apps.evidence

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.apps.evidence.clip.ClipAction
import studio.apps.evidence.clip.ClipActions
import studio.apps.evidence.clip.ClipButton
import studio.apps.evidence.clip.ClipForm
import studio.apps.evidence.clip.ClipInstant
import studio.apps.evidence.clip.ClipQuestion
import studio.apps.evidence.clip.ClipTwins
import studio.apps.evidence.clip.ClipZoom
import studio.apps.evidence.clip.DescribedClip
import studio.apps.evidence.clip.NamedPoint
import studio.apps.evidence.clip.StepControls
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.RegionId
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.ui.phone.media.ImagePoint

internal class ClipRoute @JvmOverloads constructor(
    form: ClipForm,
    small: Boolean = true,
    bad: Boolean = false,
    previous: ClipQuestion? = null,
    rows: List<ClipInstant> = listOf(
        ClipInstant(13, "First change"), ClipInstant(68, if (bad) " " else "Second change"),
    ),
) {
    var now = 0L
    val clip = ClipRef(AssetId("sample"), small, false, 100, 25)
    val engine = FakeVideoEngine { now }
    val player = engine.open(clip)
    private val view = ImagePoint(400f, 300f)
    val zoom = ClipZoom(view * 3f, view)
    var clock: () -> Long = { now }
    var dispatch: (() -> Unit) -> Unit = { it() }
    private val twins = ClipTwins(StepControls(player), zoom, view, { clock() }, 700) { dispatch(it) }
    var afterCancel: () -> Unit = {}
    val question = previous ?: ClipQuestion(clip, form)
    val answer = question.enter {
        twins.cancel()
        afterCancel()
    }
    val sent = mutableListOf<Target>()
    var afterSend: () -> Unit = {}
    var confirmations = 0
    val point = RegionId("p")
    var beforeLabel: () -> Unit = {}
    var beforeHit: () -> Unit = {}
    var pointRows: (Int) -> List<NamedPoint> = {
        listOf(NamedPoint(if (bad) "" else "Circle", .3f, .4f), NamedPoint("Square", .7f, .4f))
    }
    val described = DescribedClip(
        answer, twins, clip.frameCount, rows,
        { pointRows(it) },
        { frame, x, y ->
            beforeHit()
            hit(frame, x, y)
        },
        {
            beforeLabel()
            if (bad && it == ClipAction.UP) "Square" else it.name
        },
    ) {
        confirmations++
        answer.confirmed(it) { target -> sent.add(target).also { afterSend() } }
    }

    fun hit(frame: Int, x: Float, y: Float): RegionId? = when {
        frame !in 0..99 || y != .4f -> null
        x == .3f -> point
        x == .7f -> RegionId("q")
        else -> null
    }

    fun queue() = described.queueButtons(player.frame(), player.state.value)
    fun buttons() = described.buttons(player.frame(), player.state.value)
    fun tap(vararg labels: String) = labels.forEach { findButton(buttons(), it).activate() }

    fun delayedConfirmation(): () -> Unit {
        lateinit var deliver: () -> Unit
        dispatch = { deliver = it }
        tap("ARM", "CONFIRM")
        dispatch = { it() }
        return deliver
    }
}

internal fun findButton(nodes: List<ClipButton>, label: String): ClipButton {
    nodes.forEachIndexed { i, node -> check(node.name.isNotBlank()) { "button[$i]" } }
    check(nodes.map { it.name }.distinct().size == nodes.size) { "ambiguous" }
    return nodes.single { it.name == label }
}

class DescribedClipTest {
    @Test fun aQueuedPausedDrawCannotInterruptTheRequestToPlayAStretch() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.STRETCH, small)) {
            tap("DESCRIPTION", "First change", "FROM", "Second change", "TO", "ARM")
            val old = queue()
            val played = mutableListOf<IntRange>()
            var menu: List<ClipButton>? = null
            afterCancel = {
                afterCancel = {}
                menu = old()
            }
            answer.playSelection { played += it }
            assertEquals(listOf(13..68), played)
            assertNull(menu)
            assertNull(answer.preview)
            assertNull(old())

            // A real presentation of the same paused frame can still replace the request.
            tap("ARM")
            lateinit var fresh: () -> List<ClipButton>?
            afterCancel = {
                afterCancel = {}
                answer.present(player.frame(), player.state.value)
                fresh = queue()
            }
            answer.playSelection { error("replaced playback $it") }
            findButton(checkNotNull(fresh()), "ARM").activate()
            tap("CONFIRM")
            assertEquals(Stretch(clip.assetId, 13, 68), sent.single())
        }
    }

    @Test fun anOldPausedDrawCannotChangeTheStretchDuringPlayback() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.STRETCH, small)) {
            tap("DESCRIPTION", "First change", "FROM", "Second change", "TO")
            val old = queue()
            answer.playSelection {
                player.seekTo(it.first)
                player.play()
            }
            assertEquals(PlaybackState.Playing, player.state.value)
            assertEquals(13, player.frame())
            assertNull(answer.preview)
            val menu = old()
            if (menu != null) findButton(menu, "FROM").activate()
            assertEquals(13..68, answer.handles.range())
            assertNull(answer.preview)
            assertNull(menu)
            player.pause()
            val fresh = queue()
            assertNull(old())
            findButton(checkNotNull(fresh()), "ARM").activate()
            tap("CONFIRM")
            assertEquals(Stretch(clip.assetId, 13, 68), sent.single())
            assertEquals(if (small) null else 25, engine.stillFrame())
        }
    }

    @Test fun playbackStartingInsideALabelLookupDiscardsTheDrawAndStopsFurtherReads() {
        for (deferred in listOf(true, false)) with(ClipRoute(ClipForm.STRETCH, small = false)) {
            tap("DESCRIPTION", "First change", "FROM", "Second change", "TO")
            var reads = 0
            beforeLabel = {
                if (++reads == 1) answer.playSelection { player.play() }
            }
            if (deferred) assertNull(queue()()) else assertTrue(buttons().isEmpty())
            assertEquals(1, reads)
            assertEquals(PlaybackState.Playing, player.state.value)
            assertNull(answer.preview)
            beforeLabel = {}
            player.pause()
            tap("ARM", "CONFIRM")
            assertEquals(Stretch(clip.assetId, 13, 68), sent.single())
        }
    }

    @Test fun aSupersededDrawKeepsTheDisplayedMenuUntilItsSuccessorPublishes() {
        val actions = ClipActions()
        var presses = 0
        val shown = actions.bind { add -> add("Next") { presses++ } }.single()
        lateinit var pending: () -> List<ClipButton>?
        val draw = actions.queue { add ->
            add("Next") { error("superseded") }
            pending = actions.queue { error("cancelled by a press") }
        }
        assertNull(draw())
        shown.activate()
        shown.activate()
        assertEquals(1, presses)
        assertNull(pending())
    }


    @Test fun delayedMenusCannotReadARetiredHostOrOverwriteANestedDraw() {
        val actions = ClipActions()
        val stale = actions.queue { error("read retired labels") }
        actions.invalidate()
        lateinit var replacement: () -> List<ClipButton>?
        var count = 0
        val first = actions.queue { add ->
            add("Next") { error("used old menu") }
            replacement = actions.queue { bind -> bind("Next") { count++ } }
        }
        assertNull(stale())
        assertNull(first())
        val fresh = findButton(checkNotNull(replacement()), "Next")
        assertNull(first())
        assertNull(replacement())
        fresh.activate()
        fresh.activate()
        assertEquals(1, count)
    }


    @Test fun switchingVisitsInsideARegionHitKeepsOnlyTheNewRingAndConfirmation() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.REGION, small)) {
            tap("DESCRIPTION", "First change", "Circle")
            val send = delayedConfirmation()
            val square = findButton(buttons(), "Square")
            lateinit var stale: () -> List<ClipButton>?
            lateinit var live: ClipRoute
            lateinit var draw: () -> List<ClipButton>?
            beforeHit = {
                stale = queue()
                live = ClipRoute(ClipForm.REGION, small, previous = question)
                live.tap("DESCRIPTION", "First change", "Circle", "ARM")
                draw = live.queue()
                send()
            }
            square.activate()
            assertNull(answer.ring)
            assertNull(answer.preview)
            assertNull(stale())
            val confirm = findButton(checkNotNull(draw()), "CONFIRM")
            square.activate()
            described.close()
            send()
            assertNull(stale())
            assertEquals(0, confirmations)
            assertTrue(sent.isEmpty())
            assertEquals(point, live.answer.ring?.region)
            confirm.activate()
            confirm.activate()
            assertEquals(1, live.confirmations)
            assertEquals(RegionAt(clip.assetId, 13, point), live.sent.single())
            assertEquals(if (small) null else 25, live.engine.stillFrame())
        }
    }

    @Test fun aDrawInsideAHitStopsReadingTheOldHostAsSoonAsItsVisitRetires() {
        for (switchAt in listOf(1, 2, 9)) with(ClipRoute(ClipForm.REGION)) {
            tap("DESCRIPTION", "First change")
            val circle = findButton(buttons(), "Circle")
            var labels = 0
            lateinit var live: ClipRoute
            lateinit var send: () -> Unit
            beforeHit = {
                pointRows = { error("asked the retired host for points") }
                beforeLabel = {
                    if (++labels == switchAt) {
                        live = ClipRoute(ClipForm.REGION, previous = question)
                        live.engine.loseDecoder()
                        live.tap("DESCRIPTION", "First change", "Square")
                        send = live.delayedConfirmation()
                    }
                }
                assertNull(queue()())
            }
            circle.activate()
            assertEquals(switchAt, labels)
            assertNull(answer.ring)
            assertNull(answer.preview)
            described.close()
            send()
            send()
            assertEquals(0, confirmations)
            assertEquals(1, live.confirmations)
            assertEquals(RegionAt(clip.assetId, 13, RegionId("q")), live.sent.single())
            assertEquals(25, live.engine.stillFrame())
        }
    }

    @Test fun aReplacementDuringPointLookupDiscardsTheListBeforeReadingIt() {
        with(ClipRoute(ClipForm.REGION, small = false)) {
            tap("DESCRIPTION", "First change")
            lateinit var live: ClipRoute
            lateinit var confirm: ClipButton
            pointRows = { frame ->
                assertEquals(13, frame)
                live = ClipRoute(ClipForm.REGION, small = false, previous = question)
                live.tap("DESCRIPTION", "First change", "Circle", "ARM")
                confirm = findButton(live.buttons(), "CONFIRM")
                object : AbstractList<NamedPoint>() {
                    override val size: Int get() = error("read the retired point list")
                    override fun get(index: Int): NamedPoint = error("read the retired point")
                }
            }
            assertNull(queue()())
            described.close()
            confirm.activate()
            assertEquals(0, confirmations)
            assertEquals(RegionAt(clip.assetId, 13, point), live.sent.single())
            assertEquals(25, live.engine.stillFrame())
        }
    }

    @Test fun switchingVisitsInPointCountStopsBeforeTheFirstItem() {
        replaceDuringRead(null, instants = false)
    }

    @Test fun switchingVisitsInAPointStopsBeforeTheNextRead() {
        for (index in 0..1) replaceDuringRead(index, instants = false)
    }

    @Test fun switchingVisitsInDescriptionCountStopsBeforeTheFirstItem() {
        replaceDuringRead(null, instants = true)
    }

    @Test fun switchingVisitsInAnInstantStopsBeforeTheNextRead() {
        for (index in 0..1) replaceDuringRead(index, instants = true)
    }

    private fun lazyRoute(instants: Boolean, onRead: (Int?) -> Unit): ClipRoute {
        fun <T> lazyRows(rows: List<T>) = object : AbstractList<T>() {
            override val size: Int get() {
                onRead(null)
                return rows.size
            }
            override fun get(index: Int): T {
                onRead(index)
                return rows[index]
            }
        }
        val rows = listOf(ClipInstant(13, "First change"), ClipInstant(68, "Second change"))
        val route = ClipRoute(ClipForm.REGION, small = false, rows = if (instants) lazyRows(rows) else rows)
        route.tap("DESCRIPTION", "First change", "Circle")
        val points = route.pointRows(13)
        route.pointRows = { frame ->
            assertEquals(13, frame)
            check(!route.answer.retired) { "requested points after list retirement" }
            if (instants) points else lazyRows(points)
        }
        return route
    }

    private fun replaceDuringRead(switchAt: Int?, instants: Boolean) {
        var onRead: (Int?) -> Unit = {}
        val old = lazyRoute(instants) { onRead(it) }
        val stale = old.delayedConfirmation()
        var reads = 0
        lateinit var live: ClipRoute
        lateinit var confirm: ClipButton
        onRead = { index ->
            check(!old.answer.retired) { "read after list retirement" }
            if (index != null) assertEquals(reads++, index)
            if (index == switchAt) {
                live = ClipRoute(ClipForm.REGION, small = false, previous = old.question)
                live.tap("DESCRIPTION", "First change", "Circle", "ARM")
                confirm = findButton(live.buttons(), "CONFIRM")
            }
        }
        val outgoing = old.queue()
        assertNull(outgoing())
        assertEquals((switchAt ?: -1) + 1, reads)
        assertNull(old.answer.ring)
        assertNull(old.answer.preview)
        old.described.close()
        stale()
        assertNull(outgoing())
        assertEquals(0, old.confirmations)
        assertTrue(old.sent.isEmpty())
        assertEquals(old.point, live.answer.ring?.region)
        confirm.activate()
        confirm.activate()
        assertEquals(1, live.confirmations)
        assertEquals(RegionAt(old.clip.assetId, 13, old.point), live.sent.single())
        assertEquals(13, live.player.frame())
        assertEquals(25, live.engine.stillFrame())
    }

    @Test fun queuingDuringALazyReadWithholdsTheInlineMenu() {
        redrawDuringRead(deferred = false, cover = false)
    }

    @Test fun queuingDuringALazyReadStopsTheOutgoingDrawAtThatRead() {
        redrawDuringRead(deferred = true, cover = false)
    }

    @Test fun anImmediateUncoverDuringALazyReadKeepsOnlyTheReattachedDraw() {
        for (deferred in listOf(false, true)) redrawDuringRead(deferred, cover = true)
    }

    private fun redrawDuringRead(deferred: Boolean, cover: Boolean) {
        for (instants in listOf(false, true)) for (scheduleAt in listOf(null, 0, 1)) {
            var onRead: (Int?) -> Unit = {}
            with(lazyRoute(instants) { onRead(it) }) {
                val stale = if (cover) delayedConfirmation() else null
                if (!cover) tap("ARM")
                val obsolete = mutableListOf<() -> List<ClipButton>?>()
                lateinit var fresh: () -> List<ClipButton>?
                var scheduled = false
                var lateReads = 0
                beforeLabel = { if (scheduled) lateReads++ }
                onRead = { index ->
                    if (scheduled) lateReads++
                    else if (index == scheduleAt) {
                        if (cover) {
                            obsolete += queue()
                            val dismiss = described.block()
                            obsolete += queue()
                            dismiss()
                        }
                        fresh = queue()
                        scheduled = true
                    }
                }
                if (deferred) {
                    val outgoing = queue()
                    assertNull(outgoing())
                    obsolete += outgoing
                } else assertTrue(buttons().isEmpty(), "superseded inline menu")
                assertTrue(scheduled)
                assertEquals(0, lateReads, "lookup after scheduling a newer draw")
                onRead = {}
                beforeLabel = {}
                obsolete.forEach { assertNull(it()) }
                val menu = checkNotNull(fresh())
                val confirm = if (cover) {
                    assertNull(answer.ring)
                    assertNull(answer.preview)
                    findButton(menu, "Circle").activate()
                    tap("ARM")
                    findButton(buttons(), "CONFIRM")
                } else findButton(menu, "CONFIRM")
                obsolete.forEach { assertNull(it()) }
                assertNull(fresh())
                stale?.invoke()
                assertEquals(0, confirmations)
                assertEquals(point, answer.ring?.region)
                confirm.activate()
                confirm.activate()
                assertEquals(1, confirmations)
                assertEquals(RegionAt(clip.assetId, 13, point), sent.single())
                assertEquals(13, player.frame())
                assertEquals(25, engine.stillFrame())
            }
        }
    }

    @Test fun onlyADrawQueuedDuringDepartureStopsTheMoveAndSurvivesAStalePress() {
        for (action in listOf("NEXT", "Second change")) for (replace in listOf(false, true)) {
            with(ClipRoute(ClipForm.MOMENT, small = false)) {
                tap("DESCRIPTION", "First change", "ARM")
                val menu = buttons()
                val move = findButton(menu, action)
                val stale = findButton(menu, "CONFIRM")
                val before = queue()
                var replacement: (() -> List<ClipButton>?)? = null
                afterCancel = {
                    afterCancel = {}
                    assertNull(before())
                    if (replace) replacement = queue()
                    stale.activate()
                    move.activate()
                }
                move.activate()
                assertNull(before())
                assertNull(answer.preview)
                val frame = if (replace) 13 else if (action == "NEXT") 14 else 68
                assertEquals(frame, player.frame())
                assertEquals(if (frame == 68) 75 else 25, engine.stillFrame())
                stale.activate()
                val fresh = if (replace) checkNotNull(replacement?.invoke()) else buttons()
                assertNull(replacement?.invoke())
                findButton(fresh, "ARM").activate()
                stale.activate()
                assertEquals(0, confirmations)
                tap("CONFIRM")
                assertEquals(Moment(clip.assetId, frame), sent.single())
            }
        }
    }

    @Test fun coverDuringDepartureRetiresDeliveryAndKeepsTheDrawAfterDismissal() {
        for (action in listOf("NEXT", "Second change")) with(ClipRoute(ClipForm.MOMENT, small = false)) {
            tap("DESCRIPTION", "First change")
            val late = delayedConfirmation()
            val move = findButton(buttons(), action)
            lateinit var fresh: () -> List<ClipButton>?
            afterCancel = {
                afterCancel = {}
                val stale = queue()
                val dismiss = described.block()
                val blocked = queue()
                dismiss()
                fresh = queue()
                assertNull(stale())
                assertNull(blocked())
                late()
                move.activate()
            }
            move.activate()
            assertEquals(13, player.frame())
            assertEquals(25, engine.stillFrame())
            findButton(checkNotNull(fresh()), "ARM").activate()
            assertNull(fresh())
            late()
            assertEquals(0, confirmations)
            tap("CONFIRM")
            assertEquals(Moment(clip.assetId, 13), sent.single())
        }
    }

    @Test fun inlineReturnDuringNavigationKeepsTheFreshArmEvenWithoutDescriptions() {
        for (missing in listOf(false, true)) {
            val rows = if (missing) emptyList() else listOf(ClipInstant(68, "Second change"))
            with(ClipRoute(ClipForm.MOMENT, small = false, rows = rows)) {
                player.seekTo(13)
                if (!missing) tap("DESCRIPTION")
                val late = delayedConfirmation()
                val menu = buttons()
                val move = findButton(menu, if (missing) "NEXT" else "Second change")
                lateinit var arm: ClipButton
                afterCancel = {
                    afterCancel = {}
                    val dismiss = described.block()
                    dismiss()
                    arm = findButton(buttons(), "ARM")
                }
                move.activate()
                assertEquals(13, player.frame())
                assertEquals(25, engine.stillFrame())
                move.activate()
                arm.activate()
                late()
                assertEquals(0, confirmations)
                tap("CONFIRM")
                assertEquals(Moment(clip.assetId, 13), sent.single())
            }
        }
    }

    @Test fun replacementWithoutDescriptionsCanStepAndConfirmWithoutTheOldControls() {
        with(ClipRoute(ClipForm.MOMENT, small = false)) {
            tap("DESCRIPTION", "First change")
            val late = delayedConfirmation()
            val old = findButton(buttons(), "Second change")
            lateinit var fresh: ClipRoute
            lateinit var confirm: ClipButton
            afterCancel = {
                afterCancel = {}
                fresh = ClipRoute(ClipForm.MOMENT, small = false, previous = question, rows = emptyList())
                fresh.player.seekTo(12)
                fresh.tap("NEXT", "ARM")
                confirm = findButton(fresh.buttons(), "CONFIRM")
            }
            old.activate()
            old.activate()
            described.close()
            late()
            assertEquals(0, confirmations)
            assertEquals(13, player.frame())
            assertEquals(13, fresh.player.frame())
            assertEquals(25, fresh.engine.stillFrame())
            confirm.activate()
            confirm.activate()
            assertEquals(Moment(clip.assetId, 13), fresh.sent.single())
        }
    }

    @Test fun aReplacementDuringPresentationOrDepartureStopsTheOldMenuAndMove() {
        for (action in listOf(null, "NEXT", "Second change")) with(ClipRoute(ClipForm.MOMENT, small = false)) {
            tap("DESCRIPTION", "First change")
            val move = action?.let { findButton(buttons(), it) }
            lateinit var fresh: ClipRoute
            lateinit var draw: () -> List<ClipButton>?
            afterCancel = {
                afterCancel = {}
                fresh = ClipRoute(ClipForm.MOMENT, small = false, previous = question)
                fresh.tap("DESCRIPTION", "First change", "ARM")
                draw = fresh.queue()
            }
            if (move == null) assertNull(queue()()) else move.activate()
            assertEquals(13, player.frame())
            assertNull(answer.preview)
            assertTrue(buttons().isEmpty())
            assertNull(queue()())
            val confirm = findButton(checkNotNull(draw()), "CONFIRM")
            described.close()
            confirm.activate()
            assertEquals(0, confirmations)
            assertEquals(Moment(clip.assetId, 13), fresh.sent.single())
            assertEquals(25, fresh.engine.stillFrame())
        }
    }

    @Test fun retiringTheVisitDuringLabelLookupDiscardsTheWholeDraw() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.MOMENT, small)) {
            tap("DESCRIPTION", "First change", "ARM")
            val outgoing = queue()
            lateinit var fresh: ClipRoute
            lateinit var send: () -> Unit
            lateinit var draw: () -> List<ClipButton>?
            beforeLabel = {
                beforeLabel = {}
                fresh = ClipRoute(ClipForm.MOMENT, small, previous = question)
                fresh.tap("DESCRIPTION", "First change")
                send = fresh.delayedConfirmation()
                draw = fresh.queue()
            }
            assertNull(outgoing())
            findButton(checkNotNull(draw()), "ARM")
            assertNull(outgoing())
            assertNull(answer.preview)
            send()
            send()
            assertEquals(1, fresh.confirmations)
            assertEquals(Moment(clip.assetId, 13), fresh.sent.single())
            assertEquals(if (small) null else 25, fresh.engine.stillFrame())
        }
    }

    @Test fun namedActionsAloneAnswerAllThreeFormsOnSmallAndStills() {
        for (small in listOf(false, true)) for (form in ClipForm.entries) with(ClipRoute(form, small)) {
            player.play()
            tap("DESCRIPTION", "First change")
            now += 86_400_000
            assertEquals(13, player.frame())
            if (!small) assertEquals(25, engine.stillFrame())
            val expected = when (form) {
                ClipForm.MOMENT -> Moment(clip.assetId, 13)
                ClipForm.STRETCH -> {
                    tap("FROM", "Second change", "TO")
                    Stretch(clip.assetId, 13, 68)
                }
                ClipForm.REGION -> {
                    tap("Circle")
                    RegionAt(clip.assetId, 13, point)
                }
            }
            tap("ARM")
            assertTrue(sent.isEmpty())
            tap("CONFIRM")
            assertEquals(expected, sent.single())
            described.close()
            assertTrue(buttons().isEmpty())
        }
    }

    @Test fun endpointsMaySetAnEntireStretch() = with(ClipRoute(ClipForm.STRETCH)) {
        tap("FROM")
        player.play()
        now = 4_000
        tap("TO", "ARM", "CONFIRM")
        assertEquals(Stretch(clip.assetId, 0, 99), sent.single())
    }

    @Test fun aSilentOrAmbiguousControlBreaksTheRoute() {
        val button = ClipButton("OK") {}
        assertFailsWith<IllegalStateException> { findButton(listOf(button, ClipButton(" ") {}), "OK") }
        assertFailsWith<IllegalStateException> { findButton(listOf(button, button), "OK") }
        with(ClipRoute(ClipForm.REGION, bad = true)) {
            tap("DESCRIPTION", "First change")
            assertTrue(buttons().none { it.name.isBlank() || it.name == "Square" })
        }
    }

    @Test fun aReplacementDuringLabelLookupWinsEvenWhenTheFrameMatches() = with(ClipRoute(ClipForm.MOMENT)) {
        lateinit var next: ClipButton
        beforeLabel = {
            beforeLabel = {}
            next = findButton(buttons(), "NEXT")
        }
        assertTrue(buttons().isEmpty())
        next.activate()
        next.activate()
        assertEquals(1, player.frame())
    }

    @Test fun withdrawalDuringLabelLookupPublishesNoControls() = with(ClipRoute(ClipForm.MOMENT, small = false)) {
        tap("DESCRIPTION", "First change", "ARM")
        val old = findButton(buttons(), "CONFIRM")
        beforeLabel = {
            beforeLabel = {}
            answer.leave()
        }
        val withdrawn = buttons()
        old.activate()
        assertTrue(withdrawn.isEmpty())
        assertTrue(sent.isEmpty())
        assertEquals(25, engine.stillFrame())
        tap("ARM", "CONFIRM")
        assertEquals(Moment(clip.assetId, 13), sent.single())
    }

    @Test fun aRetainedPointCannotSelectAfterReturnToTheSameFrameBeforeRebinding() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.REGION, small)) {
            tap("DESCRIPTION", "First change")
            val old = findButton(buttons(), "Circle")
            answer.leave()
            answer.present(player.frame(), player.state.value)
            old.activate()
            assertEquals(null, answer.preview)
            tap("Square", "ARM", "CONFIRM")
            assertEquals(RegionAt(clip.assetId, 13, RegionId("q")), sent.single())
        }
    }

    @Test fun dismissingOneCoverCannotExposeAnotherOrRetireAFreshMenu() {
        for (small in listOf(false, true)) for (flip in listOf(false, true)) with(ClipRoute(ClipForm.REGION, small)) {
            tap("DESCRIPTION", "First change", "Circle", "ARM")
            val old = findButton(buttons(), "CONFIRM")
            val a = described.block()
            val b = described.block()
            val first = if (flip) b else a
            val last = if (flip) a else b
            first()
            first()
            assertTrue(buttons().isEmpty())
            assertNull(answer.preview)
            last()
            old.activate()
            assertTrue(sent.isEmpty())

            val point = findButton(buttons(), "Circle")
            val latest = described.block()
            first()
            last()
            assertTrue(buttons().isEmpty())
            latest()
            answer.present(player.frame(), player.state.value)
            point.activate()
            assertNull(answer.preview)
            if (!small) assertEquals(25, engine.stillFrame())
            tap("Square", "ARM")
            val fresh = findButton(buttons(), "CONFIRM")
            latest()
            fresh.activate()
            assertEquals(RegionAt(clip.assetId, 13, RegionId("q")), sent.single())
        }
    }

    @Test fun aCoverDuringPresentationOrLeaveRetiresEvenAnInFlightAction() {
        for (action in listOf(null, "NEXT", "Second change")) {
            for (immediate in listOf(false, true)) with(ClipRoute(ClipForm.MOMENT, small = false)) {
                tap("DESCRIPTION", "First change")
                val move = action?.let { findButton(buttons(), it) }
                lateinit var dismiss: () -> Unit
                afterCancel = {
                    afterCancel = {}
                    dismiss = described.block()
                    if (immediate) dismiss()
                }
                if (move == null) assertTrue(buttons().isEmpty()) else move.activate()
                assertEquals(13, player.frame())
                assertNull(answer.preview)
                if (!immediate) assertTrue(buttons().isEmpty())
                dismiss()
                tap("ARM", "CONFIRM")
                assertEquals(Moment(clip.assetId, 13), sent.single())
            }
        }
    }

    @Test fun dismissedCoversCannotRestoreQueuedPresentationsEvenOnTheSameFrame() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.MOMENT, small)) {
            tap("DESCRIPTION", "First change", "ARM")
            val before = queue()
            val dismiss = described.block()
            dismiss()
            assertNull(before())
            assertNull(answer.preview)

            val next = described.block()
            val during = queue()
            next()
            assertNull(during())
            assertNull(answer.preview)

            val stale = queue()
            described.block()()
            val fresh = queue()
            val arm = findButton(checkNotNull(fresh()), "ARM")
            assertNull(stale())
            assertNull(fresh())
            arm.activate()
            tap("CONFIRM")
            if (!small) assertEquals(25, engine.stillFrame())
            assertEquals(Moment(clip.assetId, 13), sent.single())
        }
    }

    @Test fun aQueuedDrawCannotOverwriteANewerDrawOrUndoNavigationOrClose() = with(ClipRoute(ClipForm.MOMENT)) {
        tap("DESCRIPTION", "First change")
        val old = queue()
        val current = queue()
        assertNull(old())
        val next = findButton(checkNotNull(current()), "NEXT")
        val pending = queue()
        next.activate()
        assertNull(pending())
        assertNull(answer.preview)
        assertEquals(14, player.frame())

        val early = queue()
        val arm = findButton(buttons(), "ARM")
        assertNull(early())
        arm.activate()
        val closing = queue()
        described.close()
        assertNull(closing())
        assertNull(queue()())
        assertNull(answer.preview)
        assertTrue(sent.isEmpty())
    }

    @Test fun aQueuedDrawInterruptedByANewMenuCannotClearIt() = with(ClipRoute(ClipForm.MOMENT)) {
        lateinit var replacement: ClipButton
        beforeLabel = {
            beforeLabel = {}
            described.block()()
            replacement = findButton(buttons(), "NEXT")
        }
        assertNull(queue()())
        replacement.activate()
        assertEquals(1, player.frame())
    }

    @Test fun schedulingDuringLabelLookupSupersedesTheDrawInProgress() = with(ClipRoute(ClipForm.MOMENT)) {
        lateinit var replacement: () -> List<ClipButton>?
        beforeLabel = {
            beforeLabel = {}
            replacement = queue()
        }
        assertNull(queue()())
        findButton(checkNotNull(replacement()), "NEXT").activate()
        assertEquals(1, player.frame())
    }

    @Test fun coversCancelPlayingControlsBeforeAnyRedraw() = with(ClipRoute(ClipForm.MOMENT)) {
        tap("DESCRIPTION", "First change")
        player.play()
        val old = findButton(buttons(), "NEXT")
        val first = described.block()
        val second = described.block()
        first()
        old.activate()
        assertEquals(PlaybackState.Playing, player.state.value)
        assertEquals(13, player.frame())
        second()
        player.pause()
        tap("ARM", "CONFIRM")
        assertEquals(Moment(clip.assetId, 13), sent.single())
    }

    @Test fun mismatchedPresentationAndRetiredControlsCannotSelectOrSeek() = with(ClipRoute(ClipForm.REGION)) {
        tap("DESCRIPTION", "First change")
        val stale = findButton(buttons(), "Circle")
        val pending = described.buttons(12, player.state.value)
        assertTrue(pending.none { it.name == "Circle" })
        stale.activate()
        assertEquals(null, answer.preview)
        val old = findButton(buttons(), "Second change")
        described.close()
        old.activate()
        assertEquals(13, player.frame())
    }
}
