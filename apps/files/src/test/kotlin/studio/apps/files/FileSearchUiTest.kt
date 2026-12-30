package studio.apps.files

import android.os.Looper
import android.view.View.MeasureSpec
import android.view.ViewConfiguration
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.apps.files.list.FileHit
import studio.apps.files.list.FileListingState
import studio.apps.files.list.FileQueries
import studio.apps.files.log.LogAnswers
import studio.apps.files.log.LogEntry
import studio.apps.files.log.LogFace
import studio.apps.files.log.logScreen
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.ViewFrames
import java.util.concurrent.Executor
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FileSearchUiTest {
    private val frames = ViewFrames()

    private val app = AppDef(AppId("archive"), "files", "A")
    private val route = AppRoute(app.id)
    private val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList(), apps = listOf(app))
    private val date = StoryDate(YEAR, ONE, ONE)
    private val header = PackHeader(manifest.id, SeasonId("s"), ONE, "", date, "")
    private val id = AssetId("notes")
    private val source = FileContent.Document(id.value, FileOrigin(header.season, ONE), THIRD)
    private val file = FileDef(id, FileDetails("work", "Notes", date), source, FileVisibility.Always)
    private val directory = FileDirectory(listOf(FileFolder("work", "Work")), listOf(file))
    private val player = Contact(ContactId("self"), "B", kind = ContactKind.ME)
    private val cast = Cast(listOf(player), emptyList())
    private val title =
        TitlePack(
            manifest,
            cast,
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            files = directory,
        )
    private val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "", null, listOf(OptionDef("B")))
    private val pages = JsonArray(listOf(JsonPrimitive("First\nSecond"), JsonPrimitive(HIT)))
    private val direction = mapOf("doc.notes" to JsonObject(mapOf("pages" to pages)))
    private val pack = EpisodePack(header, listOf(Op.Ask(ZERO), Op.Lock("", true)), listOf(ask), direction = direction)

    @Test
    fun aDelayedFirstQueryCannotReplaceTheSecondOrActivateARetainedRow() =
        runBlocking {
            val pending = ArrayDeque<Runnable>()
            val queue = Executor { pending.addLast(it) }.asCoroutineDispatcher()
            val queries = FileQueries(queue) { entry -> listOf(if (entry === file) "alpha" else "beta") }
            val other = FileDef(AssetId("desk"), FileDetails("old", "Desk", date), source, FileVisibility.Always)
            val folders = directory.folders + FileFolder("old", "Old")
            val state = FileListingState(FileDirectory(folders, listOf(file, other)), queries)
            val original = checkNotNull(state["work"]).single()
            val prior = checkNotNull(state["old"]).single()
            state.assertVisible(original, prior)
            assertTrue(pending.isEmpty())
            state.input.setTextAndPlaceCursorAtEnd("alpha")
            val first = launch(start = CoroutineStart.UNDISPATCHED) { state.refresh() }
            val waitingFirst = state.pending(original)
            state.input.setTextAndPlaceCursorAtEnd("beta")
            val second = launch(start = CoroutineStart.UNDISPATCHED) { state.refresh() }
            val waitingSecond = state.pending(prior)
            pending.removeLast().run()
            second.join()
            val secondOnly = state.ready && state["work"] == null && !state.accepts(prior)
            val hit = state["old"]?.singleOrNull()
            pending.removeFirst().run()
            first.join()
            assertTrue(waitingFirst)
            assertTrue(waitingSecond)
            assertTrue(secondOnly)
            val found = checkNotNull(hit)
            assertTrue(state["work"] == null)
            assertTrue(state.accepts(found))
            state.input.setTextAndPlaceCursorAtEnd("")
            state.assertVisible(original, prior)
            assertTrue(!state.accepts(found))
            assertTrue(pending.isEmpty())
        }

    private fun FileListingState.pending(hit: FileHit) = !ready && !accepts(hit) && !empty

    private fun FileListingState.assertVisible(vararg rows: FileHit) {
        assertTrue(ready)
        for (row in rows) assertTrue(accepts(row))
    }

    @Test
    fun aRejectedTapCannotBlankTheNextFrameWithTheSameDirectory() {
        title.playing(pack).use { run ->
            val session = run.director
            session.intent(Intent.Focus(OpContext.InApp(app.id)))
            run.advanceUntilIdle()
            val plugin = filesApp(session, title, pack, EmptyCoroutineContext)
            val host = title.filesHost(session)
            frames.mount { view ->
                view.setContent { StudioTheme(dark = false) { plugin.Screen(route, host) } }
                val before = session.state.value
                val shown = checkNotNull(session.revealedFiles(before))
                val tap = view.nodes().named(file.details.name).config[SemanticsActions.OnClick]
                session.intent(Intent.SetPace(Pace.NORMAL))
                run.advanceUntilIdle()
                val current = session.state.value
                assertTrue(current !== before && session.revealedFiles(current) === shown)
                assertTrue(tap.action?.invoke() == true)
                view.findHit()
            }
            host.close()
        }
    }

    @Test
    fun searchOpensHighlightedSecondPageAndLongPressSavesExactlyOneLine() {
        title.playing(pack).use { run ->
            val session = run.director
            val focus = OpContext.InApp(app.id)
            session.intent(Intent.Focus(focus))
            run.advanceUntilIdle()
            assertEquals(focus, session.state.value.director.focus)
            val plugin = filesApp(session, title, pack, EmptyCoroutineContext)
            val host = title.filesHost(session)
            frames.mount { view ->
                var label = ""
                var back = ""
                view.setContent {
                    StudioTheme(dark = false) {
                        back = Studio.lexicon.text(LexKeys.FILES_TITLE)
                        label = Studio.lexicon.text(LexKeys.EVIDENCE_SAVE)
                        plugin.Screen(route, host)
                    }
                }
                view.verifyFileNavigation(file.details.name, back, HIT, label) { view.nodes() }
                view.findHit()
                val pins = session.state.value.viewState.linePins
                assertTrue(pins.isEmpty())
                val line = view.nodes().named(HIT)
                assertTrue(line.config[SemanticsActions.OnLongClick].action?.invoke() == true)
                view.nodes().named(label).click()
                shadowOf(Looper.getMainLooper()).idle()
                run.advanceUntilIdle()
                val saved = session.state.value.viewState.linePins
                assertEquals(listOf(Target.Line(id, THIRD)), saved.toList())
                assertTrue(view.nodes().none { it.hasText(label) })
            }
            host.close()
        }
    }

    /** What was told over the papers of one phone is not told again over those of the next. */
    @Test
    fun theTaleOverThePapersIsThatOfThePhoneInHand() {
        val chat = ThreadDef(ThreadId("ash-room"), "C", ThreadKind.CHAT, "C", AppId("chat"), listOf(player.id))
        val devices =
            listOf("ash" to listOf(chat.id), "kit" to emptyList()).map { (id, own) ->
                Device(PhoneId(id), ContactId(id), own)
            }
        val told =
            title.copy(
                cast = Cast(listOf(player), listOf(chat)),
                tables = mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(devices))),
            )
        val focus = OpContext.InApp(app.id)
        val tales = listOf("Dust on the lid.", "A clean desk.")
        val change = Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "kit", "holder" to "kit")))
        val ops =
            listOf(Op.Enter(focus), Op.Narrate(listOf(tales.first())), Op.Ask(ZERO), change) +
                listOf(Op.Enter(focus), Op.Narrate(listOf(tales.last())), Op.Ask(ONE), Op.Lock("", true))
        val turns = PhoneTurns.TABLE.encode(PhoneTurns(PhoneId("ash"), ContactId("ash")))
        val evening =
            EpisodePack(header, ops, listOf(ask, ask), direction = direction)
                .withTables(mapOf(PhoneTurns.TABLE.name to turns))
        told.playing(evening).use { run ->
            val session = run.director
            session.intent(Intent.Focus(focus))
            run.advanceUntilIdle()
            val plugin = filesApp(session, told, evening, EmptyCoroutineContext)
            val host = told.filesHost(session)
            frames.mount { view ->
                view.setContent { StudioTheme(dark = false) { plugin.Screen(route, host) } }

                fun shown() = tales.filter { tale -> view.nodes().any { it.hasText(tale) } }
                assertEquals(listOf(tales.first()), shown())
                session.intent(Intent.Play(Input.Choose(ZERO, ZERO)))
                run.advanceUntilIdle()
                session.intent(Intent.Unlock())
                session.intent(Intent.Focus(focus))
                run.advanceUntilIdle()
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(listOf(tales.last()), shown())
            }
            host.close()
        }
    }

    @Test
    fun onlyAdjacentLogRowsOfferAnAccessibleGapAndUseSubmitsThatInterval() {
        val start = StoryClock(START)
        val end = StoryClock(END)
        val entries = persistentListOf(LogEntry(start, "Opened"), LogEntry(end, "Closed"))
        val submitted = mutableListOf<Target>()
        frames.mount { view ->
            var gap = ""
            var use = ""
            var confirm = ""
            view.setContent {
                StudioTheme(dark = false) {
                    gap = Studio.lexicon.text(LexKeys.FILES_GAP)
                    use = Studio.lexicon.text(LexKeys.EVIDENCE_USE)
                    confirm = Studio.lexicon.text(LexKeys.DECISION_CONFIRM)
                    val answers = LogAnswers(gap = { submitted.add(it) })
                    logScreen(id, entries, LogFace(persistentListOf("Time", "Event")), answers)
                }
            }
            val visible = view.nodes()
            val action = visible.named("Opened").config[SemanticsActions.CustomActions].single()
            assertEquals(gap, action.label)
            val lastActions = visible.named("Closed").config.getOrNull(SemanticsActions.CustomActions)
            assertTrue(lastActions.isNullOrEmpty())
            assertTrue(action.action())
            val selected = view.nodes()
            assertTrue(selected.named("Opened").config[SemanticsProperties.Selected])
            assertTrue(selected.named("Closed").config[SemanticsProperties.Selected])
            assertTrue(submitted.isEmpty())
            selected.named(use).click()
            view.nodes()
            assertTrue(submitted.isEmpty())
            frames.advance(ViewConfiguration.getDoubleTapTimeout().toLong())
            view.nodes().named(confirm).click()
            assertEquals(listOf<Target>(Target.Time(start, end)), submitted)
        }
    }

    private fun ComposeView.findHit() {
        val field = nodes().single { it.config.getOrNull(SemanticsActions.SetText) != null }
        assertTrue(field.config[SemanticsActions.SetText].action?.invoke(AnnotatedString("arrival")) == true)
        nodes().named(file.details.name).click()
        val line = nodes().named(HIT)
        assertTrue(line.boundsInRoot.height > ZERO)
        assertTrue(line.config.getOrNull(SemanticsProperties.Selected) != true)
        val styled = line.config[SemanticsProperties.Text].single()
        val span = styled.spanStyles.single()
        assertEquals("Arrival", styled.text.substring(span.start, span.end))
    }

    private fun SemanticsNode.click() {
        assertTrue(config[SemanticsActions.OnClick].action?.invoke() == true)
    }

    private fun SemanticsNode.hasText(value: String): Boolean =
        config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.contains(value) }

    private fun List<SemanticsNode>.named(value: String): SemanticsNode = single { it.hasText(value) }

    private fun ComposeView.nodes(): List<SemanticsNode> {
        repeat(FRAMES) {
            frames.advance(FRAME_MS)
            measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            layout(ZERO, ZERO, WIDTH, HEIGHT)
            (getChildAt(ZERO) as RootForTest).measureAndLayoutForTest()
        }
        return (getChildAt(ZERO) as RootForTest).semanticsOwner.getAllSemanticsNodes(true)
    }

    private companion object {
        const val START = 391
        const val END = 400
        const val YEAR = 2024
        const val ZERO = 0
        const val ONE = 1
        const val THIRD = 3
        const val WIDTH = 360
        const val HEIGHT = 640
        const val FRAMES = 4
        const val FRAME_MS = 16L
        const val HIT = "Arrival record"
    }
}
