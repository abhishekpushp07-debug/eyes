package studio.surfaces

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.effects
import androidx.compose.ui.viewinterop.wheels
import org.junit.Assert.*
import org.junit.Test
import studio.engine.director.*
import studio.engine.files.RevealedFiles
import studio.engine.search.DateTokens
import studio.engine.search.PhoneDates
import studio.engine.session.*
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.DateForms
import studio.script.model.ThreadKind
import studio.script.model.ir.*
import studio.script.model.pack.*
import studio.surfaces.search.*
import studio.ui.kit.components.column
import studio.ui.kit.components.controls

internal class PhoneNotebookTest {
    private val chat = ThreadId("chat")
    private val old = ThreadId("older")
    private val archive = FileDef(1, FileContent.OldChat(old))
    private val directory = FileDirectory(listOf(archive))
    private val title = TitlePack(Cast(listOf(Chat(chat, ThreadKind.CHAT), Chat(old, ThreadKind.ARCHIVE))), directory)
    private val note = Item.Bubble(2, Body.Media("9/4/2021", "“22/7/2009”"))
    private val rows = mapOf(
        chat to listOf(
            Item.Bubble(1, Body.Text("9/4/2019… 9/4/2019 and 9 D")),
            note, Item.Pill(3), Item.Bubble(4, Body.Doc("9 M 2020")), Item.Bubble(5, Body.Forward("9 D")),
            Item.Bubble(6, Body.Text("1/12/2030")),
        ),
        old to listOf(Item.Bubble(-1, Body.Text("3/5/2010"), StoryInstant(1))),
        ThreadId("unknown") to listOf(Item.Bubble(1, Body.Text("2/8/2011"))),
    )
    private val frame = SessionState(view = RevealedWorld(rows, 5))
    private val session = TitleSession(Frame(frame), RevealedFiles(FileDirectory(emptyList())))
    private val dates = PhoneDates(session, title, DateTokens(DateForms(mapOf("M" to 4), listOf("/"), listOf("D"))))
    private val page = SearchResults().also { it.frames.value = frame }
    private val spoken = ForensicsA11y.Lexicon(
        "From", "To", "Select", "Tie", "Untie", "Send", "Confirm", "Final",
        time = { error("time") }, summary = { _, _ -> error("tie") },
    )
    private val host = CaseA11y(ForensicsA11y(spoken, false, { error("speech") }) { page.frames.value })
    private val search = DaySearch<PhoneField>(emptyList())
    private val filter = SearchTimeFilter(SearchState<TimeSearch<Int>, Int>(3), search, TimeSearch(1))
    private val used = mutableListOf<PhoneField>()
    private val days = NotebookDays(host, SearchSurface<Int> { _, _ -> }, filter, search, "Day only", Int::toString) {
        listOf(CaseA11y.DayAction("Open", used::add))
    }
    private val labels = NotebookDateLabels("Any year", "Window", { "M $it" }, { "D $it" })
    private var label: (PhoneField) -> String = { it.source.name }

    private fun draw() {
        wheels.clear()
        controls.clear()
        PhoneNotebook(page, SearchScope(), ::SearchActions, TextFieldState(), days, dates, label, labels) { 0L }
        if (effects.isNotEmpty()) effects.removeAt(0)()
    }

    private fun enter() {
        draw()
        page.chip!!.open()
        draw()
        draw()
    }

    @Test fun onlyCurrentVisibleRowsReachWheelsAndTheSpokenActionUsesTheOriginalField() {
        enter()
        assertEquals(listOf("M null", "M 4"), wheels.first().displayedValues.toList())
        wheels.first().change(1)
        draw()
        assertEquals(listOf("D null", "D 9"), wheels.last().displayedValues.toList())
        wheels.last().change(1)
        draw()
        column.types.indices.forEach(column.render)
        assertEquals(listOf("heading 2019", "heading 2020", "heading 2021", "heading Day only"),
            column.labels.filter { it.startsWith("heading") })
        assertEquals(4, column.clicks.size)
        column.clicks[1]()
        assertEquals(4L, used.single().seq)
        assertEquals(OpContext.InThread(chat), used.single().context)
        assertEquals("9 M 2020", used.single().text)
    }

    @Test fun transcriptNeedsMatchingSourceAndContextAndOnlyTheAcknowledgedWordsAreScanned() {
        session.show(OpContext.InThread(old), note, "22/7/2009")
        assertEquals(listOf(1L, 2L, 4L, 5L), dates.read(frame).fields.map { it.seq })
        session.show(OpContext.InThread(chat), Item.Bubble(2, note.body), "22/7/2009")
        enter()
        assertEquals(listOf(4), days.months)
        session.show(OpContext.InThread(chat), note, "22/7/2009")
        assertTrue(days.months.isEmpty())
        draw()
        draw()
        assertEquals(listOf(4, 7), days.months)
        assertEquals("22/7/2009", dates.read(frame).fields.single { it.keys.first().month == 7 }.text)
    }

    @Test fun replacingTheFileGrantOnTheSameFrameRetiresRowsAndCallbacksBeforeRecomposition() {
        session.visible = RevealedFiles(directory)
        enter()
        assertEquals(listOf(4, 5), days.months)
        days.select(3, 5)
        draw()
        column.render(1)
        val oldAction = column.clicks.single()
        val oldWheel = wheels.first()
        session.visible = RevealedFiles(FileDirectory(listOf(archive.copy())))
        oldAction()
        oldWheel.change(1)
        assertTrue(used.isEmpty())
        assertEquals(0, days.panel.size)
        assertTrue(days.months.isEmpty())
        draw()
        draw()
        assertEquals(listOf(4), days.months)
        assertTrue(column.types.isEmpty())
        assertEquals(listOf(0, 0), wheels.map { it.value })
    }

    @Test fun grantLostDuringLocalizationDiscardsTheEntireRead() {
        session.visible = RevealedFiles(directory)
        var calls = 0
        label = { calls++; session.visible = null; "Source" }
        enter()
        assertEquals(1, calls)
        assertTrue(search.months.isEmpty())
        assertEquals(0, days.panel.size)
    }

    @Test fun lockedPausedGatedClosedReplacedAndRestartedFramesYieldNothing() {
        val page = dates.read(frame)
        val hidden = listOf(
            SessionState(false, frame.view),
            SessionState(view = frame.view, director = Director(locked = true)),
            SessionState(view = frame.view, director = Director(gate = Any())),
            SessionState(view = frame.view, director = Director(mode = DirectorMode.PAUSED)),
            SessionState(view = frame.view, playback = 2L),
        )
        for (next in hidden) {
            session.state.value = next
            assertFalse(page.current())
            assertTrue(dates.read(frame).fields.isEmpty())
            assertTrue(dates.read(next).fields.isEmpty())
        }
    }
}
