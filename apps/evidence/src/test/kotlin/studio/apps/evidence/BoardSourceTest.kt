package studio.apps.evidence

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.detail.EvidenceActions
import studio.apps.evidence.detail.EvidenceMedia
import studio.apps.evidence.picker.EvidenceRecents
import studio.apps.evidence.picker.PickerSources
import studio.apps.evidence.picker.ProofPin
import studio.engine.director.Pace
import studio.engine.query.Selectors
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.AssetId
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
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhotoServices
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
internal class BoardSourceTest {
    private val chat = OpContext.InThread(ThreadId("direct"))
    private val sender = ContactId("peer")
    private val id = TitleId("board")
    private val pin = PinDef(PinId("map"), "Map", "Location")
    private val recent = EvidenceRecents()
    private val route = AppRoute(AppId("evidence"))
    private val date = StoryDate(YEAR, FIRST, FIRST)
    private val photos =
        object : PhotoServices {
            override val images = CardPhotos()
        }

    @Test
    fun visibleGrantUsesTheMessageThreadPhotoAndBookmarkIdentity() {
        val title = fixture()
        val episode = episode()
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, clock, dispatcher = dispatcher)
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
            val row =
                session.state.value.view
                    .items(chat)
                    .filterIsInstance<Item.Bubble>()
                    .single()
            session.intent(Intent.Play(Input.SavePin(chat.id, row.seq)))
            run.advanceUntilIdle()
            assertNull(session.state.value.lastRejection)
            SessionPhoneHost(session, title, ObserveOnly, photos) {}.use { host ->
                verifyBoard(host, row.seq)
                verifyPicker(host.session)
            }
        }
    }

    private fun verifyBoard(
        host: SessionPhoneHost<AppRoute, SurfaceRequest, PhotoServices>,
        seq: Int,
    ) {
        val selected = mutableListOf<Pair<ThreadId, Int>>()
        val media =
            EvidenceMedia(openMessage = { thread, message -> selected += thread to message }, recent = recent)
        val plugin = evidenceApp(EvidenceActions(media = media), "Episode") { id -> pin.takeIf { it.id == id } }
        withShell({ StudioTheme { plugin.Screen(route, host) } }) { view ->
            fun click(label: String) {
                val action =
                    view.shellNodes().single {
                        it.config.getOrNull(SemanticsProperties.Text)?.any { value -> value.text == label } == true &&
                            it.config.contains(SemanticsActions.OnClick)
                    }
                assertTrue(assertNotNull(action.config[SemanticsActions.OnClick].action).invoke())
                view.settleShell()
            }
            assertTrue(photos.images.requested)
            click(LABEL)
            val cards = view.shellNodes().filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
            assertEquals(FIRST, cards.size)
            assertTrue(assertNotNull(cards.single().config[SemanticsActions.OnClick].action).invoke())
            view.settleShell()
            click(host.lex.text(LexKeys.EVIDENCE_SOURCE))
            assertEquals(listOf(chat.id to seq), selected)
        }
    }

    private fun verifyPicker(selectors: Selectors) {
        val inventory = runBlocking { selectors.pins.first() }
        val saved = Input.Present(INDEX, inventory.saved.single()).pin.value
        val rows =
            listOf(
                ProofPin(saved, "Bookmark", "Mine", player = true),
                ProofPin(pin.id.value, pin.title, "Episode"),
                ProofPin("future", "Future", "Hidden"),
            )
        val sources = PickerSources(selectors, inventory, rows)
        val picker = sources.inventory(photos.images, recent)
        assertEquals(listOf(pin.id.value), picker.newest.map { it.key })
        assertEquals(listOf(pin.id.value), picker.recent)
        assertEquals("cover", picker.image(pin.id.value)?.id)
        assertNull(picker.image("future"))
        assertEquals(LABEL, sources[saved]?.source)
        assertEquals(setOf(pin.id.value), sources.shown(setOf(saved)))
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

    private fun episode(): EpisodePack {
        val header = PackHeader(id, SeasonId("s1"), FIRST, LABEL, date, "")
        val image = Body.Media("photo", assets = listOf(AssetId("cover")))
        val line = Op.Say(sender, image, StoryInstant(date, StoryClock(MIDNIGHT)))
        val ops = listOf(Op.Enter(chat), line, Op.Grant(pin.id, GrantMode.AUTO), Op.Ask(INDEX), Op.Lock("End", true))
        val ask = InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Wait", null, listOf(OptionDef("OK")))
        val binding = buildJsonObject { put("source", "message(direct, 00:00, \"photo\")") }
        return EpisodePack(header, ops, listOf(ask), pins = listOf(pin), direction = mapOf("pin.2" to binding))
            .withAssets(false, listOf(AssetRef("cover", "image", false)))
    }

    private companion object {
        const val YEAR = 2028
        const val FIRST = 1
        const val INDEX = 0
        const val MIDNIGHT = 0
        const val START = 0L
        const val LABEL = "Station"
    }
}

private object ObserveOnly : PhoneNavigator<AppRoute, SurfaceRequest> {
    override fun open(
        app: AppId,
        route: AppRoute,
    ): Nothing = error("Unexpected navigation")

    override fun push(route: AppRoute): Nothing = error("Unexpected navigation")

    override fun home(): Nothing = error("Unexpected navigation")

    override fun back(): Nothing = error("Unexpected navigation")

    override fun showSurface(request: SurfaceRequest): Nothing = error("Unexpected navigation")
}
