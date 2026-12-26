package studio.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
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
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class SliceBannerTest {
    @get:Rule val frames = ActivityFrames()
    private val first = OpContext.InThread(ThreadId("direct"))
    private val next = OpContext.InThread(ThreadId("group"))
    private val sender = ContactId("peer")
    private val id = TitleId("alerts")

    @Test
    fun noticeSearchAddsOnlyTheInstalledBannerAndOpensItsThread() {
        enableReader()
        val title = fixture()
        val pack = episode()
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val owner = time.director
            time.advanceUntilIdle()
            val notice =
                owner.state.value.director.notices
                    .single()
            owner.intent(Intent.View(ViewState(route = "app/chat", openThread = first.id)))
            owner.intent(Intent.Unlock(notice))
            time.advanceUntilIdle()
            assertEquals(
                next,
                owner.state.value.director.notices
                    .single()
                    .context,
            )
            val phone = PhoneInstallation(owner, title, PluginWiring.build(title), time.clock) { Services }
            Robolectric.buildActivity(ComponentActivity::class.java).setup().use { activity ->
                val view = activity.get().mount(phone)
                repeat(SETTLE) { frames.step() }
                assertEquals(first.id, owner.state.value.viewState.openThread)
                view.openBanner()
                repeat(SETTLE) {
                    time.advance(NOW)
                    frames.step()
                }
                assertEquals(next.id, owner.state.value.viewState.openThread)
            }
        }
    }

    private fun enableReader() {
        val app = RuntimeEnvironment.getApplication()
        val manager = checkNotNull(app.getSystemService(AccessibilityManager::class.java))
        val reader = AccessibilityServiceInfo().apply { feedbackType = AccessibilityServiceInfo.FEEDBACK_SPOKEN }
        shadowOf(manager).apply {
            setEnabledAccessibilityServiceList(listOf(reader))
            setEnabled(true)
            setTouchExplorationEnabled(true)
        }
        assertTrue(manager.isEnabled && manager.isTouchExplorationEnabled)
    }

    private fun ComponentActivity.mount(phone: PhoneInstallation): ComposeView {
        val root = ComposeView(this)
        setContentView(root)
        root.setContent {
            Box(Modifier.padding(top = INSET.dp)) {
                StudioTheme(reduceMotion = true) { StoryPhone(phone, { null }, {}, {}) }
                AndroidView(factory = { unrelatedButton() }, modifier = Modifier.align(Alignment.BottomStart))
            }
        }
        return root
    }

    private fun ComponentActivity.unrelatedButton() =
        ComposeView(this).apply {
            setContent {
                val live = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                BasicText("Other", live.clickable(role = Role.Button) { error("Unrelated content") })
            }
        }

    private fun ComposeView.openBanner() {
        fun isArrival(node: SemanticsNode) =
            SemanticsProperties.LiveRegion in node.config && node.labels().any { ARRIVAL in it }
        val ordinary = sliceNodes()
        assertTrue(ordinary.none(::isArrival))
        val withBanner = sliceNodes(includeBanner = true)
        assertEquals(ordinary.size.inc(), withBanner.size)
        val banner = withBanner.single(::isArrival)
        assertTrue(banner.boundsInWindow.top > banner.boundsInRoot.top)
        assertTrue(banner.action()?.invoke() == true)
    }

    private fun fixture(): TitlePack {
        val manifest = TitleManifest(id, LABEL, FIRST, EngineApi.CURRENT, seasons = emptyList())
        val contacts = listOf(Contact(ContactId("me"), "Me", kind = ContactKind.ME), Contact(sender, "Jo"))
        val members = contacts.map { it.id }
        val app = AppId("chat")
        val direct = ThreadDef(first.id, "Jo", ThreadKind.CHAT, "Jo", app, members)
        val group = ThreadDef(next.id, "Work", ThreadKind.GROUP, "Work", app, members)
        val catalog = CatalogEntry(id, LABEL, FIRST, "", null, emptyList(), EngineApi.CURRENT)
        val cast = Cast(contacts, listOf(direct, group))
        return TitlePack(manifest, cast, emptyMap(), catalog, emptyMap(), emptyMap(), false)
    }

    private fun episode(): EpisodePack {
        val header = PackHeader(id, SeasonId("s1"), FIRST, LABEL, StoryDate(YEAR, FIRST, FIRST), "")
        val ops =
            listOf(
                Op.Enter(first),
                Op.Say(sender, Body.Text("Opened")),
                Op.Enter(next),
                Op.Say(sender, Body.Text(ARRIVAL)),
                Op.Enter(OpContext.InScene),
                Op.Ask(INDEX),
                Op.Lock("Done", true),
            )
        val wait = InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Wait", null, listOf(OptionDef("OK")))
        return EpisodePack(header, ops, listOf(wait))
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    private companion object {
        const val LABEL = "Alerts"
        const val ARRIVAL = "Waiting"
        const val YEAR = 2024
        const val FIRST = 1
        const val INDEX = 0
        const val NOW = 0L
        const val SETTLE = 32
        const val INSET = 24
    }
}
