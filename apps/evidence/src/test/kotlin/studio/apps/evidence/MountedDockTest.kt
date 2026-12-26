package studio.apps.evidence

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.apps.evidence.drop.PlaybackDock
import studio.apps.evidence.drop.PlaybackEvidenceDock
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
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
import studio.script.model.PhoneProfile
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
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
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Haptics
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.LocalDirectedCues
import studio.ui.phone.plugin.LocalEvidenceAnchors
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.evidenceSource
import studio.ui.phone.plugin.evidenceViewer
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MountedDockTest {
    @Test
    fun aDisplayedSourceTravelsOnceAndRestoringTheDockDoesNotReplayIt() = MountedDock().checkDock(true)

    @Test
    fun anOffscreenSourceStillAdvancesTheCountWithoutTravel() = MountedDock().checkDock(false)

    @Test
    fun anOffscreenGrantIsSpokenOnceEvenWithoutAFlight() = MountedDock().checkDock(visible = false, reader = true)

    @Test
    fun aDirectedGrantTravelsWithoutASecondConfirmation() = MountedDock().checkDock(visible = true, directed = true)
}

/** A real grant and retained host, shared by the behavior checks and the timed reference. */
internal class MountedDock(
    private val dark: Boolean = false,
    private val before: (ComposeView) -> Unit = {},
    private val arrival: (ComposeView) -> Unit = {},
) {
    private val chat = OpContext.InThread(ThreadId("direct"))
    private val sender = ContactId("peer")
    private val id = TitleId("board")
    private val pin = PinDef(PinId("map"), "Map", "Location")
    private val photos =
        object : PhotoServices {
            override val images = CardPhotos()
        }

    fun checkDock(
        visible: Boolean,
        reader: Boolean = false,
        directed: Boolean = false,
    ) {
        val title = fixture()
        val pack = episode()
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { run ->
            val owner = run.director
            run.advanceUntilIdle()
            owner.intent(Intent.SetPace(Pace.INSTANT))
            owner.intent(Intent.Unlock())
            owner.intent(Intent.Focus(chat))
            run.advanceUntilIdle()
            val message = owner.message()
            assertNull(owner.state.value.pinArrival(pin.id))
            SessionPhoneHost(owner, title, EvidenceNavigation, photos) {}.use { host ->
                val display = Display(owner, title.manifest, directed)
                withShell({ display.Content(host, message.seq.takeIf { visible }) }) { view ->
                    before(view)
                    if (reader) view.enableReader()
                    owner.intent(Intent.Play(Input.Choose(ZERO, ZERO)))
                    run.advanceUntilIdle()
                    assertNotNull(owner.state.value.pinArrival(pin.id))
                    arrival(view)
                    view.settleShell()
                    val count = host.lex.text(LexKeys.EVIDENCE_PICKER_COUNT, "count" to FIRST.toString())
                    val notice = if (reader) host.lex.text(LexKeys.EVIDENCE_SAVED, "title" to pin.title) else null
                    display.verify(view, visible, count, notice)
                }
            }
        }
    }

    private fun TitleSession.message() =
        state.value.view
            .items(chat)
            .filterIsInstance<Item.Bubble>()
            .single()

    private fun ComposeView.enableReader() {
        val service = checkNotNull(context.getSystemService(AccessibilityManager::class.java))
        shadowOf(service).setEnabled(true)
    }

    private inner class Display(
        owner: TitleSession,
        manifest: TitleManifest,
        private val directed: Boolean,
    ) {
        private var shown by mutableStateOf(true)
        private var viewer by mutableStateOf(false)
        private val touches = mutableListOf<HapticSpec>()
        private val titles = mutableSetOf<PinId>()
        private val dock =
            PlaybackDock(owner, manifest) {
                titles += it
                pin.title
            }

        @Composable
        fun Content(
            host: AppPluginHost,
            seq: Int?,
        ) {
            StudioTheme(dark = dark) {
                CompositionLocalProvider(
                    LocalDirectedCues provides directed,
                    LocalEvidenceAnchors provides dock.anchors,
                    LocalHapticPlayer provides { touches += it },
                ) {
                    Box(Modifier.fillMaxSize()) {
                        if (seq != null) {
                            val place = Modifier.align(Alignment.CenterEnd).size(SOURCE.dp)
                            Box(place.evidenceSource(chat.id, seq))
                        }
                        if (viewer) evidenceViewer()
                        if (shown) PlaybackEvidenceDock(host, dock)
                    }
                }
            }
        }

        fun verify(
            view: ComposeView,
            visible: Boolean,
            spoken: String,
            notice: String?,
        ) {
            val count =
                view.shellNodes().single {
                    spoken in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                }
            assertTrue(count.boundsInRoot.center.x < view.width / HALF)
            val tabWidth = count.size.width
            assertTrue(tabWidth > ZERO)
            assertEquals(tabWidth, dock.anchors.dockWidthPx)
            assertEquals(if (visible || notice != null) setOf(pin.id) else emptySet(), titles)
            assertEquals(notice, count.config.getOrNull(SemanticsProperties.StateDescription))
            if (notice != null) assertEquals(LiveRegionMode.Polite, count.config[SemanticsProperties.LiveRegion])
            viewer = true
            view.settleShell()
            assertTrue(dock.anchors.viewing)
            assertTrue(view.shellNodes().none { it.config.contains(SemanticsProperties.Text) })
            shown = false
            view.settleShell()
            assertEquals(ZERO, dock.anchors.dockWidthPx)
            viewer = false
            shown = true
            view.settleShell()
            assertTrue(view.shellNodes().none { it.config.contains(SemanticsProperties.LiveRegion) })
            assertEquals(tabWidth, dock.anchors.dockWidthPx)
            assertEquals(if (directed) emptyList() else listOf(Haptics.confirm), touches)
        }
    }

    private fun fixture(): TitlePack {
        val api = EngineApi.CURRENT
        val manifest =
            TitleManifest(
                id,
                LABEL,
                FIRST,
                api,
                seasons = emptyList(),
                attention = AttentionMode.FREE,
                phone = PhoneProfile(evidenceDockLeft = true),
            )
        val contacts = listOf(Contact(ContactId("me"), "Me", kind = ContactKind.ME), Contact(sender, LABEL))
        val thread = ThreadDef(chat.id, LABEL, ThreadKind.CHAT, LABEL, AppId("chat"), contacts.map { it.id })
        val catalog = CatalogEntry(id, LABEL, FIRST, "", null, emptyList(), api)
        return TitlePack(manifest, Cast(contacts, listOf(thread)), emptyMap(), catalog, emptyMap(), emptyMap(), false)
    }

    private fun episode(): EpisodePack {
        val date = StoryDate(YEAR, FIRST, FIRST)
        val header = PackHeader(id, SeasonId("s1"), FIRST, LABEL, date, "")
        val line = Op.Say(sender, Body.Text("Here"), StoryInstant(date, StoryClock(ZERO)))
        val ops = listOf(Op.Enter(chat), line, Op.Ask(ZERO), Op.Grant(pin.id), Op.Ask(FIRST), Op.Lock("End", true))
        val ask = InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Wait", null, listOf(OptionDef("OK")))
        val binding = buildJsonObject { put("source", "message(direct, 00:00, \"Here\")") }
        return EpisodePack(header, ops, listOf(ask, ask), pins = listOf(pin), direction = mapOf("pin.3" to binding))
    }

    private companion object {
        const val YEAR = 2028
        const val ZERO = 0
        const val FIRST = 1
        const val HALF = 2f
        const val SOURCE = 60
        const val LABEL = "Station"
    }
}
