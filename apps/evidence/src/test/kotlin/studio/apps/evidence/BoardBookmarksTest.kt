package studio.apps.evidence

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.putJsonArray
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.board.EvidenceBookmarks
import studio.apps.evidence.detail.EvidenceActions
import studio.engine.director.Pace
import studio.engine.query.NotebookReader
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.AttentionMode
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
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BoardBookmarksTest {
    private val chat = OpContext.InThread(ThreadId("direct"))
    private val sender = ContactId("peer")
    private val id = TitleId("board")
    private val route = AppRoute(AppId("evidence"))
    private val date = StoryDate(YEAR, FIRST, FIRST)

    @Test
    fun aSignedPageAppearsUnderMineAndRemovalLeavesTheStoryAlone() {
        val title = fixture()
        val notebook =
            OpContext.InApp(
                title.manifest.apps
                    .single { it.kind == "ledger" }
                    .id,
            )
        val episode = episode(notebook)
        reading(title, episode).use { time ->
            val session = time.director
            time.advance(START)
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(notebook))
            time.advanceUntilIdle()
            session.intent(Intent.Play(Input.Fill(INDEX, listOf(FIRST))))
            time.advanceUntilIdle()
            assertNull(session.state.value.lastRejection)
            val reader = NotebookReader(session, title.manifest)
            val signed = session.state.value
            val page = reader.signed(signed).single()
            time.scope.launch { assertTrue(reader.setBookmark(signed, page, true)) }
            time.advanceUntilIdle()
            assertEquals(FIRST, session.state.value.viewState.pagePins.size)
            session.intent(Intent.Focus(OpContext.InApp(route.app)))
            time.advanceUntilIdle()
            verifyPage(title, time)
        }
    }

    private fun verifyPage(
        title: TitlePack,
        time: VirtualDirector<TitleSession, SessionState>,
    ) {
        val session = time.director
        val initial = session.state.value.committedInputs
        val installed = readingBookmarks(session, title)
        val actions = EvidenceActions(source = { error("A page is not a message") }, bookmarks = installed)
        val plugin = evidenceApp(actions)
        SessionPhoneHost(session, title, EvidenceNavigation, Unit) {}.use { host ->
            val proof = runBlocking { host.session.pins.first() }
            assertTrue(proof.saved.isEmpty() && proof.held.isEmpty())
            withShell({ StudioTheme { plugin.Screen(route, host) } }) { view ->
                view.settle(time)
                view.clickLabel(host.lex.text(LexKeys.EVIDENCE_MINE))
                view.settle(time)
                val card = view.shellNodes().single { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
                assertTrue(assertNotNull(card.config[SemanticsActions.OnClick].action).invoke())
                view.settle(time)
                assertTrue("Found red" in view.labels())
                assertTrue(view.labels().none { "blue" in it })
                view.checkReading(host.lex, "Found red")
                view.clickLabel(host.lex.text(LexKeys.EVIDENCE_REMOVE))
                view.settle(time)
                val remaining = session.state.value.viewState.pagePins
                assertTrue(remaining.isEmpty())
                assertTrue("Found red" !in view.labels())
            }
        }
        assertEquals(initial, session.state.value.committedInputs)
    }

    @Test
    fun firstDocumentLineShowsItsOwnTextAndCanBeRemoved() {
        val file = AssetId("notes")
        val title = withNotes(file)
        val pack = notesEpisode()
        reading(title, pack).use { time ->
            val session = time.director
            val browser =
                title.manifest.apps
                    .single { it.kind == "files" }
                    .id
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(OpContext.InApp(browser)))
            time.advanceUntilIdle()
            val line = Target.Line(file, FIRST)
            time.scope.launch { assertTrue(session.setLinePin(session.state.value, line, true)) }
            time.advanceUntilIdle()
            session.intent(Intent.Focus(OpContext.InApp(route.app)))
            time.advanceUntilIdle()
            verifyLine(title, time)
        }
    }

    private fun verifyLine(
        title: TitlePack,
        time: VirtualDirector<TitleSession, SessionState>,
    ) {
        val session = time.director
        val actions = EvidenceActions(bookmarks = readingBookmarks(session, title))
        val plugin = evidenceApp(actions)
        SessionPhoneHost(session, title, EvidenceNavigation, Unit) {}.use { host ->
            withShell({ StudioTheme { plugin.Screen(route, host) } }) { view ->
                view.settle(time)
                view.clickLabel(host.lex.text(LexKeys.EVIDENCE_MINE))
                view.settle(time)
                val card = view.shellNodes().single { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
                assertTrue(assertNotNull(card.config[SemanticsActions.OnClick].action).invoke())
                view.settle(time)
                assertTrue("Desk notes · 1" in view.labels())
                assertTrue("First text" in view.labels())
                assertTrue("Second text" !in view.labels())
                view.checkReading(host.lex, "First text")
                view.clickLabel(host.lex.text(LexKeys.EVIDENCE_REMOVE))
                view.settle(time)
                val remaining = session.state.value.viewState.linePins
                assertTrue(remaining.isEmpty())
                assertTrue("First text" !in view.labels())
            }
        }
    }

    private fun withNotes(file: AssetId): TitlePack {
        val origin = FileOrigin(SeasonId("s1"), FIRST)
        val body = FileContent.Document("notes", origin, TWO)
        val details = FileDetails("box", "Desk notes", date)
        val record = FileDef(file, details, body, FileVisibility.Always)
        val files = FileDirectory(listOf(FileFolder("box", "Records")), listOf(record))
        return fixture().copy(files = files)
    }

    private fun reading(
        title: TitlePack,
        episode: EpisodePack,
    ) = VirtualDirector(
        { scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, title, episode, clock, dispatcher = dispatcher)
        },
        { it.state },
    )

    private fun notesEpisode(): EpisodePack {
        val header = PackHeader(id, SeasonId("s1"), FIRST, LABEL, date, "")
        val ops = listOf(Op.Ask(INDEX), Op.Lock("End", true))
        val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Wait", null, listOf(OptionDef("OK")))
        val pages =
            buildJsonObject {
                putJsonArray("pages") {
                    add(JsonPrimitive("First text"))
                    add(JsonPrimitive("Second text"))
                }
            }
        return EpisodePack(header, ops, listOf(ask), direction = mapOf("doc.notes" to pages))
    }

    private fun ComposeView.labels(): List<String> =
        shellNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }

    private fun ComposeView.clickLabel(label: String) {
        val node =
            shellNodes().single {
                it.config.getOrNull(SemanticsProperties.Text)?.any { text -> text.text == label } == true &&
                    it.config.contains(SemanticsActions.OnClick)
            }
        assertTrue(assertNotNull(node.config[SemanticsActions.OnClick].action).invoke())
    }

    private fun ComposeView.settle(time: VirtualDirector<TitleSession, SessionState>) {
        // Start the click on Android first. Read, validate, and remove each cross the session mailbox.
        settleShell()
        repeat(BARRIERS) {
            time.advanceUntilIdle()
            settleShell()
        }
    }

    private fun episode(notebook: OpContext): EpisodePack {
        val header = PackHeader(id, SeasonId("s1"), FIRST, LABEL, date, "")
        val line = listOf(PagePart.Text("Found "), PagePart.Blank("blue"))
        val page = PageDef(listOf(line), listOf("blue", "red"))
        val ops = listOf(Op.Enter(notebook), Op.Page(INDEX), Op.Ask(INDEX), Op.Lock("End", true))
        val ask = InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Wait", null, listOf(OptionDef("OK")))
        return EpisodePack(header, ops, listOf(ask), pages = listOf(page))
    }

    private fun fixture(): TitlePack {
        val api = EngineApi.CURRENT
        val manifest = TitleManifest(id, LABEL, FIRST, api, seasons = emptyList(), attention = AttentionMode.FREE)
        val contacts = listOf(Contact(ContactId("me"), "Me", kind = ContactKind.ME), Contact(sender, LABEL))
        val thread = ThreadDef(chat.id, LABEL, ThreadKind.CHAT, LABEL, AppId("chat"), contacts.map { it.id })
        val catalog = CatalogEntry(id, LABEL, FIRST, "", null, emptyList(), api)
        val words = mapOf(LexKeys.NOTICE_PHOTO to "Image")
        return TitlePack(manifest, Cast(contacts, listOf(thread)), words, catalog, emptyMap(), emptyMap(), false)
    }

    private companion object {
        const val YEAR = 2028
        const val FIRST = 1
        const val TWO = 2
        const val INDEX = 0
        const val BARRIERS = 4
        const val START = 0L
        const val LABEL = "Station"
    }
}

internal object EvidenceNavigation : PhoneNavigator<AppRoute, SurfaceRequest> {
    override fun open(
        app: AppId,
        route: AppRoute,
    ): Nothing = error("Unexpected navigation")

    override fun push(route: AppRoute): Nothing = error("Unexpected navigation")

    override fun home(): Nothing = error("Unexpected navigation")

    override fun back(): Nothing = error("Unexpected navigation")

    override fun showSurface(request: SurfaceRequest): Nothing = error("Unexpected navigation")
}
