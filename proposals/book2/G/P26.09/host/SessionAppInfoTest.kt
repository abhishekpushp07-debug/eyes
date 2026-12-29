package studio.ui.phone

import studio.engine.query.AppNotice
import studio.engine.query.AppReveal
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
import studio.engine.query.AppDisclosure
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
    private val reveals = listOf(
        AppReveal(1, Emit.ItemAdded(place, request, 7)),
        AppReveal(2, Emit.Opened(4)),
        AppReveal(3, Emit.Closed(4, CloseReason.CHOSEN), Input.Choose(4, 1), at),
    )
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
    private fun SessionAppInfo.open(source: SessionState = session.state.value, through: Long = 3): AppInfoPage? =
        longPress(source, null, AppDisclosure(source, through, reveals), notices)?.open()?.mount()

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
            session.state.value = stale
            assertNull(slot().open())
        }
        session.state.value = initial
        assertEquals("Files", slot().open()?.rows?.single()?.label)
        assertTrue(actor.requests.isEmpty())
    }

    @Test
    fun closeNeedsItsOwnDisclosureEvenWhenNoNewItemAppears() {
        val original = session.state.value
        assertEquals("None", slot().open(through = 2)?.rows?.single()?.value)
        assertEquals("Files", slot().open()?.rows?.single()?.label)
        val rewind = original.copy(playback = 1)
        session.state.value = rewind
        assertNull(slot().longPress(rewind, null, AppDisclosure(original, 3, reveals), notices))
        assertEquals("None", slot().open(through = 2)?.rows?.single()?.value)
    }

    @Test
    fun onlyTheDirectorDecisionGateAndAnUntriedAppOptionEnableAnswer() {
        val waiting = session.state.value.director.copy(mode = DirectorMode.WAITING_FOCUS)
        session.state.value = state(waiting)
        assertNull(assertNotNull(slot().open()).answer)
        session.state.value = state(waiting, Pending(optional = setOf(0)))
        assertNotNull(slot().open()?.answer)
        session.state.value = state(pending = Pending(mapOf(0 to Attempt(listOf(0)))))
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
        session.state.value = session.state.value.copy()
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
}
