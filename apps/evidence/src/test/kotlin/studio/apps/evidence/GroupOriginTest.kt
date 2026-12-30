package studio.apps.evidence

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.board.EvidenceBookmarks
import studio.apps.evidence.detail.EvidenceActions
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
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
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InfoPage
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class GroupOriginTest {
    private val chat = OpContext.InThread(ThreadId("station"))
    private val sender = ContactId("peer")
    private val id = TitleId("board")
    private val pin = PinDef(PinId("map"), "Register", "Shared note")
    private val route = AppRoute(AppId("evidence"))
    private val date = StoryDate(YEAR, FIRST, FIRST)

    /** What the story does while he reads the page. */
    private var meanwhile = {}
    private val photos =
        object : PhotoServices {
            override val images = CardPhotos()
        }

    @Test
    fun heldGroupSourceOpensTheRevealedPageAndBackKeepsTheQuestion() {
        checkSource(player = false)
    }

    @Test
    fun aSavedIntroductionNamesTheExactRow() {
        checkSource(player = true)
    }

    @Test
    fun aGrantAloneCannotRevealAFuturePage() {
        checkSource(player = false, visible = false)
    }

    @Test
    fun aRevealedPageCannotStandInForTheGrantsMissingTopic() {
        checkSource(player = false, topic = ThreadId("depot"))
    }

    @Test
    fun theGroupPageStaysOpenWhenTheStoryGoesOn() {
        checkSource(player = true, goesOn = true)
    }

    private fun checkSource(
        player: Boolean,
        visible: Boolean = true,
        topic: ThreadId = chat.id,
        goesOn: Boolean = false,
    ) {
        val title = title()
        val pack = episode(player, visible, topic)
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { run ->
            val session = run.director
            run.advance(START)
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(
                Intent.Unlock(
                    session.state.value.director.notices
                        .singleOrNull(),
                ),
            )
            session.intent(Intent.Focus(chat))
            run.advanceUntilIdle()
            if (player) {
                val target = InfoTarget(chat.id, ROW)
                run.scope.launch { assertTrue(session.setInfoPin(session.state.value, target, true)) }
                run.advanceUntilIdle()
            }
            val prompt = assertNotNull(session.state.value.interaction)
            val before = session.state.value
            if (goesOn) meanwhile = { run.goesOn() }
            SessionPhoneHost(session, title, EvidenceNavigation, photos) {}.use { host ->
                inspect(session, host, player, visible && topic == chat.id)
            }
            run.advanceUntilIdle()
            assertEquals(prompt, session.state.value.interaction)
            if (goesOn) assertNotSame(before, session.state.value) else assertSame(before, session.state.value)
        }
    }

    private fun VirtualDirector<TitleSession, SessionState>.goesOn() {
        director.intent(Intent.SetPace(Pace.NORMAL))
        advanceUntilIdle()
    }

    private fun inspect(
        session: TitleSession,
        host: AppPluginHost,
        player: Boolean,
        visible: Boolean,
    ) {
        var rendered = false
        val bookmarks =
            EvidenceBookmarks(
                session,
                host.title.manifest,
                { _, page, _ -> LABEL to page.page.description },
            ) { page, row ->
                assertEquals(chat.id, page.page.thread)
                assertEquals(if (player) ROW else null, row)
                rendered = true
                Text(page.page.description)
            }
        val plugin = evidenceApp(EvidenceActions(bookmarks = bookmarks)) { id -> pin.takeIf { it.id == id } }
        withShell({ StudioTheme { plugin.Screen(route, host) } }) { view ->
            val tile = view.shellNodes().single { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
            assertTrue(assertNotNull(tile.config[SemanticsActions.OnClick].action).invoke())
            view.settleShell()
            val label = host.lex.text(LexKeys.EVIDENCE_SOURCE)
            assertEquals(visible, view.containsText(label))
            if (visible) {
                val remove = if (player) view.boardAction(host.lex.text(LexKeys.EVIDENCE_REMOVE)) else null
                view.visitSource(label, remove)
            }
            assertEquals(visible, rendered)
        }
    }

    private fun ComposeView.visitSource(
        label: String,
        remove: (() -> Boolean)?,
    ) {
        val open = boardAction(label)
        assertTrue(open())
        if (remove != null) assertFalse(remove())
        assertFalse(open())
        settleShell()
        for (moment in listOf({}, meanwhile)) {
            moment()
            settleShell()
            assertTrue(containsText(ABOUT))
            assertTrue(!containsText(label), "The page closed under his eyes")
        }
        (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
        settleShell()
        assertTrue(containsText(label))
    }

    private fun ComposeView.containsText(label: String) =
        shellNodes().any { it.config.getOrNull(SemanticsProperties.Text)?.any { word -> word.text == label } == true }

    private fun title(): TitlePack {
        val api = EngineApi.CURRENT
        val manifest = TitleManifest(id, LABEL, FIRST, api, seasons = emptyList(), attention = AttentionMode.FREE)
        val contacts = listOf(Contact(ContactId("me"), "Me", kind = ContactKind.ME), Contact(sender, LABEL))
        val group = ThreadDef(chat.id, LABEL, ThreadKind.GROUP, LABEL, AppId("chat"), contacts.map { it.id })
        val catalog = CatalogEntry(id, LABEL, FIRST, "", null, emptyList(), api)
        return TitlePack(manifest, Cast(contacts, listOf(group)), emptyMap(), catalog, emptyMap(), emptyMap(), false)
    }

    private fun episode(
        player: Boolean,
        visible: Boolean,
        topic: ThreadId,
    ): EpisodePack {
        val header = PackHeader(id, SeasonId("s1"), FIRST, LABEL, date, "")
        val at = StoryInstant(date, StoryClock(INDEX))
        val line = Op.Sys(SysEvent("group.created", mapOf("who" to LABEL)), at)
        val ops = mutableListOf<Op>(Op.Enter(chat), line)
        if (!player) ops += Op.Grant(pin.id, GrantMode.AUTO)
        ops += listOf(Op.Ask(INDEX), Op.Lock("End", true))
        val page = InfoPage(chat.id, sender, at, ABOUT, emptyList(), emptyList(), if (visible) EARLY else FUTURE)
        val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Which?", null, listOf(OptionDef("OK")))
        val source = buildJsonObject { put("source", "info(${topic.value})") }
        return EpisodePack(
            header,
            ops,
            listOf(ask),
            pins = listOf(pin),
            infoPages = listOf(page),
            direction = if (player) emptyMap() else mapOf("pin.2" to source),
        )
    }

    private companion object {
        const val YEAR = 2028
        const val FIRST = 1
        const val INDEX = 0
        const val START = 0L
        const val EARLY = 1L
        const val FUTURE = 90L
        const val LABEL = "Station"
        const val ROW = "description"
        const val ABOUT = "Visible group introduction"
    }
}
