package studio.app

import android.app.Application
import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.TestDispatchers
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.settings.HubQuality
import studio.ui.settings.HubSettings
import studio.ui.settings.SettingsScreen
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class)
internal class SettingsSessionTest {
    @Test
    fun changesThroughTheScreenEditorKeepEveryPreferenceAfterReload() =
        runTest {
            val fixture = TestGraph(TestDispatchers(testScheduler), TestPacks())
            val host = RootHost(fixture.graph, backgroundScope, null)
            assertTrue(fixture.graph.loadSettings().update { it.copy(lastTitle = MINI_ID) })
            val next =
                HubSettings(
                    fast = true,
                    autoSend = true,
                    haptics = false,
                    interfaceVolume = INTERFACE_LEVEL,
                    voiceVolume = VOICE_LEVEL,
                    ambienceVolume = AMBIENCE_LEVEL,
                    reduceMotion = true,
                    textSizeStep = LARGER_TEXT,
                    quality = HubQuality.HIGH,
                )
            host.editor.change(next)
            testScheduler.runCurrent()
            val restored = fixture.settings().state.value
            assertEquals(next, restored.toHubSettings())
            assertEquals(MINI_ID, restored.lastTitle)
        }

    @Test
    fun autoSendClickReachesTheRunningDirectorWithinOneFrame() {
        session().use { time ->
            val session = time.director
            time.advanceUntilIdle()
            val notice =
                session.state.value.director.notices
                    .single()
            session.intent(Intent.Unlock(notice))
            time.advanceUntilIdle()
            // Eliminate the reading delay so a pending send observes the new flag immediately.
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advanceUntilIdle()
            assertNotNull(session.state.value.director.ready)
            val before = HubSettings()
            tapAutoSend(before) { after -> session.applyReadingSettings(before, after) }
            time.advance(FRAME_MS)
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        }
    }

    private fun tapAutoSend(
        before: HubSettings,
        changed: (HubSettings) -> Unit,
    ) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                StudioTheme { SettingsScreen(before, persistentListOf(), changed, {}, {}) }
            }
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            view.layout(ZERO, ZERO, WIDTH, HEIGHT)
            val root = (view.getChildAt(ZERO) as ViewRootForTest).semanticsOwner.rootSemanticsNode
            val node = assertNotNull(root.autoSendRow())
            val click = assertNotNull(node.config.getOrNull(SemanticsActions.OnClick)?.action)
            assertTrue(click())
        }
    }

    private fun SemanticsNode.autoSendRow(): SemanticsNode? {
        val labels = config.getOrNull(SemanticsProperties.Text).orEmpty()
        if (labels.any { it.text == "Auto-send" } && SemanticsActions.OnClick in config) return this
        return children.firstNotNullOfOrNull { it.autoSendRow() }
    }

    private fun session(): VirtualDirector<TitleSession, SessionState> {
        val title = assertNotNull(TitlePack.decode(Fixtures.bytes("build/titles/mini/title.pack")).getOrNull())
        val pack = assertNotNull(PackCodec.V1.decode(Fixtures.bytes("build/titles/mini/s1/e01.pack")).getOrNull())
        val player = title.cast.contacts.first { it.kind == ContactKind.ME }
        val thread =
            OpContext.InThread(
                title.cast.threads
                    .first()
                    .id,
            )
        val line = Op.Say(player.id, Body.Text("Hello"))
        val script = EpisodePack(pack.header, listOf(Op.Enter(thread), line, Op.Lock("End", true)))
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, script, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    }
}

private const val FRAME_MS = 16L
private const val WIDTH = 412
private const val HEIGHT = 915
private const val ZERO = 0
private const val INTERFACE_LEVEL = 0.2f
private const val VOICE_LEVEL = 0.4f
private const val AMBIENCE_LEVEL = 0.7f
private const val LARGER_TEXT = 2
