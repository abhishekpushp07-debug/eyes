package studio.surfaces

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.effects
import androidx.compose.runtime.release
import androidx.compose.ui.viewinterop.wheels
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import studio.engine.director.*
import studio.engine.files.RevealedFiles
import studio.engine.search.DateTokens
import studio.engine.search.DisplayedRow
import studio.engine.search.PhoneDates
import studio.engine.session.*
import studio.engine.world.*
import studio.kernel.AppId
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.DateForms
import studio.script.model.ThreadKind
import studio.script.model.ir.*
import studio.script.model.ir.Target
import studio.script.model.pack.*
import studio.surfaces.search.*
import studio.ui.kit.components.column
import studio.ui.kit.components.controls

internal class PhoneNotebookTest {
    private val chat = ThreadId("chat")
    private val old = ThreadId("older")
    private val archive = FileDef(AssetId("archive"), FileContent.OldChat(old))
    private val paper = FileDef(AssetId("paper"), FileContent.Document())
    private val directory = FileDirectory(listOf(archive, paper))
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
    private val tokens = DateTokens(DateForms(mapOf("M" to 4), listOf("/"), listOf("D")))
    private var dates = PhoneDates(session, title, tokens)
    private val page = SearchResults().also { it.frames.value = frame }
    private val spoken = ForensicsA11y.Lexicon(
        "From", "To", "Select", "Tie", "Untie", "Send", "Confirm", "Final",
        time = { error("time") }, summary = { _, _ -> error("tie") },
    )
    private val host = CaseA11y(ForensicsA11y(spoken, false, { error("speech") }) { page.frames.value })
    private val search = DaySearch<PhoneField>(emptyList())
    private val filter = SearchTimeFilter(SearchState<TimeSearch<Int>, Int>(3), search, TimeSearch(1))
    private val used = mutableListOf<PhoneField>()
    private val jumps = mutableListOf<Pair<ThreadId, Long>>()
    private val navigation = SearchSurface<ThreadId> { thread, seq -> jumps.add(thread to seq) }
    private var open = CaseA11y.DayAction<PhoneField>("Open", used::add)
    private val days = NotebookDays(host, navigation, filter, search, "Day only", Int::toString) {
        listOf(open)
    }
    private val labels = NotebookDateLabels("Any year", "Window", { "M $it" }, { "D $it" })
    private var label: (PhoneField) -> String = { it.shown.source.name }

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
        assertEquals(4L, used.single().shown.seq)
        assertEquals(OpContext.InThread(chat), used.single().shown.context)
        assertEquals("9 M 2020", used.single().shown.text)
    }

    @Test fun transcriptNeedsMatchingSourceAndContextAndOnlyTheAcknowledgedWordsAreScanned() {
        session.show(OpContext.InThread(old), note, "22/7/2009")
        assertEquals(listOf(1L, 2L, 4L, 5L), runBlocking { dates.read(frame) }.fields.map { it.shown.seq })
        session.show(OpContext.InThread(chat), Item.Bubble(2, note.body), "22/7/2009")
        enter()
        assertEquals(listOf(4), days.months)
        session.show(OpContext.InThread(chat), note, "22/7/2009")
        assertTrue(days.months.isEmpty())
        draw()
        draw()
        assertEquals(listOf(4, 7), days.months)
        val page = runBlocking { dates.read(frame) }
        assertEquals("22/7/2009", page.fields.single { it.shown.keys.first().month == 7 }.shown.text)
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
        val page = runBlocking { dates.read(frame) }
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
            assertTrue(runBlocking { dates.read(frame) }.fields.isEmpty())
            assertTrue(runBlocking { dates.read(next) }.fields.isEmpty())
        }
    }

    private fun thirdEpisode() {
        val next = SessionState(view = frame.view, episode = Episode(3))
        page.frames.value = next
        session.state.value = next
    }

    @Test fun earlierRowsShareOneHeadingWithLiveRowsButKeepTheirOwnAddressAndOnlyScanOnTheWorker() {
        thirdEpisode()
        val ui = Thread.currentThread()
        val past = HistoryItem(true, 1, Item.Bubble(1, Body.Media("9/4/2019", "3/8/2010")), 1)
        val other = Item.Bubble(3, Body.Text("5/11/2016"))
        var calls = 0
        session.earlier = { thread ->
            assertNotSame(ui, Thread.currentThread())
            assertEquals(chat, thread)
            calls++
            listOf(
                past, HistoryItem(true, 2, Item.Bubble(3, Body.Text("7/2/2015")), 2),
                HistoryItem(false, 1, other, 3), HistoryItem(true, 0, other, 4),
                HistoryItem(true, 3, other, 5), HistoryItem(true, 4, other, 6),
                HistoryItem(true, 1, Item.Bubble(0, other.body), 7), HistoryItem(true, 1, Item.Pill(1), 8),
            )
        }
        label = {
            assertSame(ui, Thread.currentThread())
            if (it.earlier != null) "Earlier" else "Live"
        }
        enter()
        assertEquals(listOf(2, 4), days.months)
        days.select(9, 4)
        draw()
        column.types.indices.forEach(column.render)
        assertEquals(1, calls)
        assertEquals(1, column.labels.count { it == "heading 2019" })
        assertEquals(listOf("label Live", "label Earlier"), column.labels.filter { it.startsWith("label") }.take(2))
        column.clicks[1]()
        assertSame(past, used.single().earlier)
        assertEquals(1L, used.single().shown.seq)
        days.refresh()
        draw()
        column.render(1)
        column.clicks.single()()
        assertNull(used.last().earlier)
        assertEquals(1L, used.last().shown.seq)
    }

    @Test fun aGrantLostDuringEarlierReplayDiscardsBothEarlierAndLiveFieldsBeforeLocalization() {
        thirdEpisode()
        session.earlier = {
            session.visible = null
            listOf(HistoryItem(true, 1, Item.Bubble(1, Body.Text("1/2/2010")), 1))
        }
        label = { error("revoked") }
        enter()
        assertTrue(days.months.isEmpty())
        assertTrue(search.months.isEmpty())
        assertEquals(0, days.panel.size)
    }

    private val drop = Item.PinDrop(2, PinId("A"))
    private val pin = DisplayedRow.Pin(OpContext.InThread(chat), drop, "9/4/2019", "9 M 2019")
    private val files = OpContext.InApp(AppId("files"))
    private val line = DisplayedRow.Paper(files, paper, 2, "9/4/2019")
    private val group = VisibleInfo(InfoPage(chat), setOf("created", "event-2"))
    private val info = DisplayedRow.Info(group, "event-2", "9/4/2019")

    private fun evidence(through: Int = 2, granted: Int = 2): SessionState {
        val ui = Thread.currentThread()
        val pack = EpisodePack(mapOf(paper.id to listOf("29/8/2011", "9/4/2019")), group) {
            assertNotSame(ui, Thread.currentThread())
        }
        val items = mapOf(chat to listOf(Item.Bubble(1, Body.Text("9/4/2019")), drop))
        val world = World(Inventory(mapOf(drop.pin to PinState(granted))))
        val next = SessionState(view = RevealedWorld(items, through, world, pack))
        page.frames.value = next
        session.state.value = next
        session.visible = RevealedFiles(directory)
        return next
    }

    @Test fun oneHeadingAndSeparateSpokenActionsKeepBothPinFieldsThePaperLineAndTheExactInfoRow() {
        val next = evidence()
        val shown = mutableListOf(pin, line, info)
        assertTrue(dates.acknowledge(next)!!(shown))
        shown.clear()
        enter()
        assertEquals(listOf(4), days.months)
        days.select(9, 4)
        draw()
        column.types.indices.forEach(column.render)
        assertEquals(listOf("heading 2019"), column.labels.filter { it.startsWith("heading") })
        assertEquals(listOf("INFO", "PAPER_LINE", "PIN", "PIN", "MESSAGE"),
            column.labels.filter { it.startsWith("label ") }.map { it.removePrefix("label ") })
        for (index in 1..5) {
            days.refresh()
            draw()
            column.render(index)
            column.clicks.single()()
        }
        assertEquals(listOf(InfoTarget(chat, "event-2"), Target.Line(paper.id, 2),
            Target.Pin(drop.pin), Target.Pin(drop.pin), null), used.map { it.target })
        assertEquals(listOf("9 M 2019", "9/4/2019"), used.slice(2..3).map { it.shown.text })
        assertTrue(used.all { it.earlier == null })
    }

    @Test fun unacknowledgedLinesAndHiddenOrCopiedSourcesNeverReachTheWheels() {
        val next = evidence()
        val stale = VisibleInfo(InfoPage(chat), group.rows)
        val other = DisplayedRow.Pin(OpContext.InThread(chat), Item.PinDrop(2, drop.pin), "7/6/2010", "")
        assertTrue(dates.acknowledge(next)!!(listOf(
            other, DisplayedRow.Paper(files, paper.copy(), 1, "29/8/2011"),
            DisplayedRow.Paper(files, paper, 2, "5/7/2010"), DisplayedRow.Paper(files, paper, 0, "4/6/2008"),
            DisplayedRow.Info(stale, "created", "8/9/2018"), DisplayedRow.Info(group, "event-3", "5/2/2013"),
        )))
        label = { field -> assertNull(field.target); "Message" }
        enter()
        assertEquals(listOf(4), days.months)
        days.select(9, 4)
        assertEquals(2, days.panel.size)
    }

    @Test fun duplicatesMissingGrantsAndUnrevealedRowsAreRefusedEvenWithAcknowledgements() {
        val next = evidence(through = 1)
        session.visible = RevealedFiles(FileDirectory(emptyList()))
        assertTrue(dates.acknowledge(next)!!(listOf(pin, info, line)))
        label = { field -> assertNull(field.target); "Message" }
        enter()
        assertEquals(listOf(4), days.months)
        val another = evidence(granted = 3)
        assertTrue(dates.acknowledge(another)!!(listOf(pin, line, info, line, info)))
        draw()
        draw()
        days.select(9, 4)
        assertEquals(2, days.panel.size)
    }

    @Test fun replacingHistoryRetiresActionsAndWheelsAndAStaleRendererCannotRestoreThem() {
        val next = evidence()
        val late = dates.acknowledge(next)!!
        assertTrue(dates.acknowledge(next)!!(listOf(line, info)))
        enter()
        days.select(9, 4)
        draw()
        column.render(1)
        val oldAction = column.clicks.single()
        val oldWheel = wheels.first()
        assertTrue(dates.acknowledge(next)!!(emptyList()))
        assertFalse(late(listOf(line, info)))
        oldAction()
        oldWheel.change(1)
        assertTrue(used.isEmpty())
        assertEquals(0, days.panel.size)
        assertTrue(days.months.isEmpty())
        draw()
        draw()
        assertEquals(2, days.panel.size)
        column.render(1)
        column.clicks.single()()
        assertNull(used.single().target)
    }

    @Test fun changingTheGrantOrFrameBeforeAcknowledgementInvalidatesTheReceipt() {
        val next = evidence()
        val lateGrant = dates.acknowledge(next)!!
        session.visible = RevealedFiles(directory)
        assertFalse(lateGrant(listOf(line)))
        val lateFrame = dates.acknowledge(next)!!
        evidence()
        assertFalse(lateFrame(listOf(pin, info)))
        assertNull(dates.acknowledge(next))
        label = { field -> assertNull(field.target); "Message" }
        enter()
        days.select(9, 4)
        assertEquals(2, days.panel.size)
    }

    @Test fun newestCaptureWinsEvenIfTheOlderRendererReportsFirstOrDisposesLate() {
        val next = evidence()
        val older = dates.acknowledge(next)!!
        val newer = dates.acknowledge(next)!!
        assertFalse(older(listOf(pin)))
        DisplayedDateRows(newer, listOf(info))
        val disposeInfo = release
        assertFalse(newer(listOf(pin)))
        val paperDraw = dates.acknowledge(next)!!
        DisplayedDateRows(paperDraw, listOf(line))
        disposeInfo()
        enter()
        days.select(9, 4)
        draw()
        column.render(1)
        column.clicks.single()()
        assertEquals(Target.Line(paper.id, 2), used.single().target)
    }

    @Test fun rendererDisposalWithdrawsSpeechTouchAndWheelsWithoutCancellingTheNextDraw() {
        val next = evidence()
        DisplayedDateRows(dates.acknowledge(next)!!, listOf(pin))
        val disposePin = release
        enter()
        days.select(9, 4)
        draw()
        val group = days.groups.single()
        val heading = days.panel[0] as NotebookPanel.Heading
        column.render(1)
        val redraw = dates.acknowledge(next)!!
        disposePin()
        assertFalse(group.section.speakHeading())
        assertFalse(heading.speak())
        assertFalse(group.rows.first().actions.single().perform())
        column.clicks.single()()
        wheels.first().change(0)
        assertTrue(used.isEmpty())
        assertTrue(days.months.isEmpty())
        assertTrue(redraw(listOf(info)))
        draw()
        draw()
        assertEquals(9 to 4, days.selection)
        assertEquals(3, days.panel.size)
    }

    @Test fun aLostGrantOrTranscriptChangeSpendsTheCaptureEvenIfTheOldGrantReturns() {
        val next = evidence()
        val grant = session.visible
        val lost = dates.acknowledge(next)!!
        session.visible = null
        assertFalse(lost(listOf(pin)))
        session.visible = grant
        assertFalse(lost(listOf(pin)))
        val transcript = dates.acknowledge(next)!!
        session.show(OpContext.InThread(chat), note, "22/7/2009")
        assertFalse(transcript(listOf(info)))
        val abandoned = dates.acknowledge(next)!!
        abandoned.withdraw()
        assertFalse(abandoned(listOf(line)))
        assertTrue(dates.acknowledge(next)!!(listOf(line)))
    }

    @Test fun localeRoundTripRetiresTheOldReaderAndItsLocalizedRowsEvenWithIdenticalDateForms() {
        val next = evidence()
        dates = rememberPhoneDates(session, title, tokens, "en")
        val english = dates
        assertSame(english, rememberPhoneDates(session, title, tokens, "en"))
        val disposeEnglish = release
        assertTrue(english.acknowledge(next)!!(listOf(pin)))
        val late = english.acknowledge(next)!!
        enter()
        days.select(9, 4)
        draw()
        val old = days.groups.single()
        column.render(1)
        val click = column.clicks.single()
        dates = rememberPhoneDates(session, title, tokens, "fr")
        val disposeFrench = release
        disposeEnglish()
        assertFalse(old.section.speakHeading())
        assertTrue(days.months.isEmpty())
        click()
        dates = rememberPhoneDates(session, title, tokens, "en")
        disposeFrench()
        assertNotSame(english, dates)
        assertFalse(late(listOf(line)))
        assertNull(english.acknowledge(next))
        assertTrue(runBlocking { english.read(next) }.fields.isEmpty())
        draw()
        draw()
        assertEquals(2, days.panel.size)
        click()
        assertTrue(used.isEmpty())
        column.render(1)
        column.clicks.single()()
        assertNull(used.single().target)
    }

    @Test fun openNeverFallsThroughFromARefusedEarlierMessageToALiveTwin() {
        thirdEpisode()
        val past = HistoryItem(true, 1, Item.Bubble(1, Body.Text("9/4/2019")), 1)
        session.earlier = { listOf(past) }
        val earlier = mutableListOf<Pair<ThreadId, HistoryItem>>()
        open = phoneOpen("Open", navigation, { thread, item ->
            earlier.add(thread to item)
            false
        }, { _, _ -> error("evidence") })
        enter()
        days.select(9, 4)
        draw()
        column.render(2)
        repeat(2) { column.clicks.single()() }
        assertEquals(listOf(chat to past), earlier)
        assertTrue(jumps.isEmpty())
        days.refresh()
        draw()
        column.render(1)
        val live = column.clicks.single()
        live()
        assertTrue(days.minimized)
        days.restore()
        live()
        assertEquals(listOf(chat to 1L), jumps)
    }

    @Test fun evidenceOpenPassesTheExactTargetAndContextAndNeverJumpsByPostingNumber() {
        val next = evidence()
        val opened = mutableListOf<Pair<Ctx, Target>>()
        open = phoneOpen("Open", navigation, { _, _ -> error("history") }, { context, target ->
            opened.add(context to target)
            false
        })
        DisplayedDateRows(dates.acknowledge(next)!!, listOf(line, info))
        enter()
        days.select(9, 4)
        draw()
        column.render(1)
        column.clicks.single()()
        days.refresh()
        draw()
        column.render(2)
        column.clicks.single()()
        assertEquals(listOf(OpContext.InThread(chat) to InfoTarget(chat, "event-2"),
            files to Target.Line(paper.id, 2)), opened)
        assertTrue(jumps.isEmpty())
    }
}
