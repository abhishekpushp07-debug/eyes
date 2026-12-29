package studio.ui.phone

import studio.engine.query.AppNotice
import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.AppDef
import studio.script.model.ir.Details
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.ui.phone.shell.AppInfoHost
import studio.ui.phone.shell.AppInfoPage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Gate
import studio.engine.vm.Step
import studio.engine.session.*
import studio.engine.world.Attempt
import studio.engine.world.Pending
import studio.engine.world.World
import studio.ui.phone.shell.SessionAppInfo

internal class SessionAppInfoTest {
    private val app = AppDef.defaults.first()
    private val panel = Details(Target.App(app.id))
    private val place = OpContext.InScene
    private val at = StoryInstant(StoryDate(2024, 2, 29), StoryClock(300))
    private val event = SysEvent("perm.request", emptyMap())
    private val request = Item.Pill(1, at, event)
    private val notices = mapOf(7 to AppNotice.Permission(app.id, event, 4, 1, listOf("Files")))
    private val first = Step(World(), listOf(Emit.ItemAdded(place, request, 7), Emit.Opened(4)))
    private val last = Step(World(), listOf(Emit.Closed(4, CloseReason.CHOSEN)))
    private val labels = AppInfoPage.Labels("Info", "By", "Date", "Permissions", "None", "Size", "Use") {
        it.clock.format()
    }

    private fun state(
        director: DirectorState = DirectorState(locked = false, revealed = 1),
        pending: Pending = Pending(),
        rows: List<Item> = listOf(request),
    ): SessionState {
        val search = InteractionDef(
            Presentation.TOOL, "search", Resolution.RETRY, "Find", null, listOf(OptionDef("A", targets = listOf(panel))),
        )
        val view = View(
            World(pending), 1, Pack(listOf(search)), InteractionView(0, Presentation.TOOL, place), mapOf(place to rows),
        )
        return SessionState(view, director, SessionStatus.PLAYING)
    }

    private val actor = Actor(state())
    private val session = TitleSession(actor, Title(Manifest(AppDef.defaults)))
    private val journal = AppInfoHost.Journal()
    private var icon: AppDef? = app
    private var reads = 0
    private val ui = ArrayDeque<() -> Unit>()
    private val misses = mutableListOf<SessionState>()
    private fun slot() = SessionAppInfo(session, journal, labels, { reads++; icon }, ui::addLast, misses::add)
    private fun SessionAppInfo.open(source: SessionState = session.state.value, through: Int = 3): AppInfoPage? {
        actor.seed(source, first, last, at, Input.Choose(4, 1), through - 2)
        return longPress(source, null, notices)?.open()?.mount()
    }

    @Test
    fun directorAndVisiblePrefixMustAgreeBeforeAnyGrantAppears() {
        val initial = session.state.value
        val director = initial.director
        for (stale in listOf(
            state(director.copy(locked = true)),
            state(director.copy(gate = Gate(0, "wait"))),
            state(director.copy(revealed = 0)),
            state(rows = emptyList()),
            initial.copy(status = SessionStatus.CLOSED),
        )) {
            actor.current.value = stale
            assertNull(slot().open())
        }
        actor.current.value = initial
        assertEquals("Files", slot().open()?.rows?.single()?.label)
        assertTrue(actor.requests.isEmpty())
    }

    @Test
    fun closeNeedsItsOwnDisclosureEvenWhenNoNewItemAppears() {
        val original = session.state.value
        assertEquals("None", slot().open(through = 2)?.rows?.single()?.value)
        assertEquals("Files", slot().open()?.rows?.single()?.label)
        val rewind = original.copy(playback = 1)
        actor.current.value = rewind
        assertNull(slot().longPress(rewind, null, notices))
        assertEquals("None", slot().open(through = 2)?.rows?.single()?.value)
    }

    @Test
    fun onlyTheDirectorDecisionGateAndAnUntriedAppOptionEnableAnswer() {
        val waiting = session.state.value.director.copy(mode = DirectorMode.WAITING_FOCUS)
        actor.current.value = state(waiting)
        assertNull(assertNotNull(slot().open()).answer)
        actor.current.value = state(waiting, Pending(optional = setOf(0)))
        assertNotNull(slot().open()?.answer)
        actor.current.value = state(pending = Pending(mapOf(0 to Attempt(listOf(0)))))
        assertNull(assertNotNull(slot().open()).answer)
    }

    @Test
    fun confirmedPanelKeepsItsReservationAcrossDisposal() {
        val original = session.state.value
        val holder = slot()
        assertTrue(assertNotNull(holder.open()?.rows?.single()?.answer).confirm())
        holder.dismiss()
        val request = actor.requests.single()
        assertSame(original, request.source)
        assertEquals(Input.Submit(0, panel), request.input)
        assertFalse(journal.begin(Any()) { error("pending title write") })
        request.completed(true, null)
        assertNull(assertNotNull(slot().open()).answer)
        ui.removeFirst()()
        assertNull(assertNotNull(slot().open()).answer)
        assertEquals(1, actor.requests.size)
        assertTrue(misses.isEmpty())
    }

    @Test
    fun unnamedAppStaysALocalMissWithoutWriting() {
        icon = AppDef.defaults.last()
        assertTrue(assertNotNull(slot().open()?.answer).confirm())
        assertSame(session.state.value, misses.single())
        assertTrue(actor.requests.isEmpty())
    }

    @Test
    fun replacedPublicationOrIconCannotUseTheOriginalQuestion() {
        val first = assertNotNull(slot().open()?.answer)
        val replacement = session.state.value.copy()
        actor.current.value = state()
        actor.current.value = replacement
        assertFalse(first.confirm())
        val next = assertNotNull(slot().open()?.answer)
        icon = null
        assertFalse(next.confirm())
        assertTrue(actor.requests.isEmpty())
    }

    @Test
    fun refusalRequiresFreshPressAndLateReceiptCannotSettleAChildEdit() {
        assertTrue(assertNotNull(slot().open()?.answer).confirm())
        val request = actor.requests.single()
        request.completed(false, null)
        ui.removeFirst()()
        val next = assertNotNull(slot().open()?.answer)
        val edit = Any()
        lateinit var terminal: (Boolean) -> Boolean
        assertTrue(journal.begin(edit) { terminal = it })
        val before = reads
        assertFalse(next.confirm())
        assertEquals(before, reads)
        request.completed(true, null)
        ui.removeFirst()()
        assertTrue(terminal(true))
        assertFalse(journal.acknowledge(Any()))
        assertNull(assertNotNull(slot().open()).answer)
        assertTrue(journal.acknowledge(edit))
        assertEquals(1, actor.requests.size)
        assertTrue(assertNotNull(slot().open()?.answer).confirm())
        assertEquals(2, actor.requests.size)
    }

    private inner class Mounted(persistent: Boolean = false) {
        val grantedAt = StoryInstant(StoryDate(2024, 3, 1), StoryClock(5))
        val ask = InteractionView(4, Presentation.DIALOG, place, listOf(Option(0), Option(1)))
        val search = InteractionView(0, Presentation.TOOL, place)
        val pack = checkNotNull(state().view.pack)
        val initial = state().copy(view = View(
            World(clock = grantedAt, question = ask), 1, pack, ask, mapOf(place to listOf(request)),
        ))
        val writer = Actor(initial, mounted = true, persistent = persistent)
        val title = TitleSession(writer, Title(Manifest(AppDef.defaults)))
        val holder = SessionAppInfo(title, journal, labels, { app }, ui::addLast, misses::add)
        val responses = mutableListOf<Boolean>()

        init {
            writer.begin(Step(initial.view.raw, first.emits))
            pack.transition = { input ->
                when (input) {
                    is Input.Choose -> Step(
                        World(clock = at, question = search),
                        listOf(Emit.Held(1), Emit.Closed(4, CloseReason.CHOSEN), Emit.Opened(0)),
                    )
                    Input.Submit(0, panel) -> Step(World(), listOf(Emit.Closed(0, CloseReason.CHOSEN)))
                    else -> error("unexpected input")
                }
            }
        }

        fun choose(option: Int) {
            title.playFrom(initial, Input.Choose(4, option)) { accepted, _ -> responses.add(accepted) }
            writer.drain()
        }

        fun page(): AppInfoPage? = holder.longPress(title.state.value, null, notices)?.open()?.mount()
    }

    @Test
    fun mountedChoiceAndRowCrossActorAndDirectorWithoutANewItem() = with(Mounted()) {
        assertEquals("None", page()?.rows?.single()?.value)
        choose(1)
        assertEquals(listOf(true), responses)
        assertEquals(1, title.state.value.view.revealed)
        assertEquals("None", page()?.rows?.single()?.value)
        assertNull(page()?.answer)
        writer.advance()
        assertEquals(1, title.state.value.view.revealed)
        val row = assertNotNull(page()).rows.single()
        assertEquals("Files", row.label)
        assertEquals(grantedAt.clock.format(), row.value)
        assertTrue(assertNotNull(row.answer).confirm())
        holder.dismiss()
        assertNull(page()?.answer)
        writer.drain()
        assertEquals(listOf<Input>(Input.Choose(4, 1), Input.Submit(0, panel)), writer.inputs())
        assertFalse(journal.begin(Any()) { error("writer still reserved") })
        ui.removeFirst()()
        assertNull(assertNotNull(page()).answer)
    }

    @Test
    fun deniedAndUnlistedChoicesNeverGrant() = with(Mounted()) {
        choose(7)
        assertEquals(listOf(false), responses)
        assertTrue(writer.inputs().isEmpty())
        choose(0)
        writer.advance()
        assertEquals("None", page()?.rows?.single()?.value)
        assertEquals(listOf(false, true), responses)
    }

    @Test
    fun directorChangeBetweenPressAndMailboxReadRefusesTheSubmission() = with(Mounted()) {
        choose(1)
        writer.advance()
        assertTrue(assertNotNull(page()?.answer).confirm())
        writer.pause()
        writer.drain()
        assertEquals(listOf<Input>(Input.Choose(4, 1)), writer.inputs())
        ui.removeFirst()()
        assertTrue(journal.ready(title.state.value))
    }

    @Test
    fun queuedAndLaterTapsAreBothRejectedWhenActorStops() = with(Mounted()) {
        choose(1)
        writer.advance()
        assertTrue(assertNotNull(page()?.answer).confirm())
        writer.cancel()
        ui.removeFirst()()
        assertTrue(assertNotNull(page()?.answer).confirm())
        ui.removeFirst()()
        assertEquals(listOf<Input>(Input.Choose(4, 1)), writer.inputs())
        assertTrue(journal.ready(title.state.value))
    }

    @Test
    fun saveHoldsTheGrantBehindTheVisibleDialogUntilAcknowledged() = with(Mounted(persistent = true)) {
        choose(1)
        val saved = writer.capture()
        writer.advance()
        assertSame(initial, title.state.value)
        assertEquals("None", page()?.rows?.single()?.value)
        assertNull(page()?.answer)
        saved()
        assertEquals(1, title.state.value.committedInputs)
        assertEquals("Files", page()?.rows?.single()?.label)
        assertTrue(assertNotNull(page()?.answer).confirm())
        writer.drain()
        ui.removeFirst()()
        assertNull(page()?.answer)
        assertEquals(listOf<Input>(Input.Choose(4, 1), Input.Submit(0, panel)), writer.inputs())
    }

    @Test
    fun partialSaveShowsOnlyItsOwnDisclosureEvenAfterAnotherInput() = with(Mounted(persistent = true)) {
        choose(1)
        val beforeClose = writer.capture()
        writer.advance()
        writer.apply(Input.Submit(0, panel))
        val finished = writer.capture()
        beforeClose()
        assertEquals(1, title.state.value.committedInputs)
        assertEquals(DirectorMode.HOLDING, title.state.value.director.mode)
        assertEquals("None", page()?.rows?.single()?.value)
        finished()
        assertEquals(2, title.state.value.committedInputs)
        assertEquals("Files", page()?.rows?.single()?.label)
        beforeClose()
        assertEquals(2, title.state.value.committedInputs)
        assertEquals("Files", page()?.rows?.single()?.label)
    }

    @Test
    fun memoryOnlyPublicationAndRecoveryKeepTheSameGrant() = with(Mounted(persistent = true)) {
        choose(1)
        writer.advance()
        writer.fail()
        assertTrue(title.state.value.saveHealth is SaveHealth.FAILING)
        assertEquals("Files", page()?.rows?.single()?.label)
        writer.capture()()
        assertEquals(SaveHealth.OK, title.state.value.saveHealth)
        assertEquals("Files", page()?.rows?.single()?.label)
    }

    @Test
    fun onlyCopiesWithTheSameViewDirectorAndPlaybackInheritTheDisclosure() {
        for (change in listOf<(SessionState) -> SessionState>(
            { it.copy(playback = it.playback.inc()) },
            { it.copy(view = state().view) },
            { it.copy(director = it.director.copy(), committedInputs = 2) },
        )) with(Mounted()) {
            choose(1)
            writer.advance()
            val frame = title.state.value
            writer.offer(frame.copy(committedInputs = 1))
            assertEquals("Files", page()?.rows?.single()?.label)
            writer.offer(change(title.state.value))
            assertNull(page())
        }
    }

    @Test
    fun restorationInvalidatesTheDisplayedGrantAndDiscardsOldSaveCallbacks() = with(Mounted(persistent = true)) {
        choose(1)
        writer.advance()
        val old = writer.capture()
        writer.fail()
        val visible = title.state.value
        val answer = assertNotNull(page()?.answer)
        writer.begin(last, restoring = true)
        old()
        assertSame(visible, title.state.value)
        assertFalse(answer.confirm())
        assertNull(page())
        assertEquals(listOf<Input>(Input.Choose(4, 1)), writer.inputs())
    }

    @Test
    fun restorationInvalidatesAnUnopenedMenuAndAPendingMount() {
        for (open in listOf(false, true)) with(Mounted()) {
            choose(1)
            writer.advance()
            val visible = title.state.value
            val menu = assertNotNull(holder.longPress(visible, null, notices))
            val placement = if (open) assertNotNull(menu.open()) else null
            writer.begin(last, restoring = true)
            assertSame(visible, title.state.value)
            if (placement == null) assertNull(menu.open()) else assertNull(placement.mount())
        }
    }

    @Test
    fun restoredLastStepAloneCannotReconstructPermissionHistory() = with(Mounted()) {
        choose(1)
        writer.advance()
        assertEquals("Files", page()?.rows?.single()?.label)
        writer.begin(last, restoring = true)
        assertNull(page())
    }
}
