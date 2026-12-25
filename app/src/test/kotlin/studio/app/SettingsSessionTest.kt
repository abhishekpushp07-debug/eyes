package studio.app

import android.app.Application
import android.view.View.MeasureSpec
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
import studio.ui.testkit.ViewFrames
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
                    soundEnabled = !host.editor.local.soundEnabled,
                    lightHaptics = !host.editor.local.lightHaptics,
                    objects3d = !host.editor.local.objects3d,
                    hints = !host.editor.local.hints,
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
            withSettings(before, { after -> session.applyReadingSettings(before, after) }) { semantics, _ ->
                val node = assertNotNull(semantics.rootSemanticsNode.find { it.isAutoSendRow() })
                val click = assertNotNull(node.config.getOrNull(SemanticsActions.OnClick)?.action)
                assertTrue(click())
            }
            time.advance(FRAME_MS)
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        }
    }

    @Test
    fun volumeOffersMuteAndFullVolumeWhileKeepingTheAdjustableAction() {
        val before = HubSettings(interfaceVolume = INTERFACE_LEVEL)
        var current = before
        withSettings(before, { current = it }) { semantics, frames ->
            for ((label, volume) in listOf("Mute" to MUTED, "Full volume" to FULL_VOLUME)) {
                val slider = semantics.interfaceSlider()
                val action = assertNotNull(slider.config.getOrNull(SemanticsActions.CustomActions)).single()
                assertEquals(label, action.label)
                assertTrue(action.action())
                assertEquals(before.copy(interfaceVolume = volume), current)
                frames.advance(FRAME_MS)
            }
            val adjust =
                assertNotNull(
                    semantics
                        .interfaceSlider()
                        .config
                        .getOrNull(SemanticsActions.SetProgress)
                        ?.action,
                )
            assertTrue(adjust(INTERFACE_LEVEL))
            assertEquals(before, current)
        }
    }

    private fun withSettings(
        before: HubSettings,
        changed: (HubSettings) -> Unit,
        check: (SemanticsOwner, ViewFrames) -> Unit,
    ) {
        val frames = ViewFrames()
        frames.mount { view ->
            var current by mutableStateOf(before)
            view.setContent {
                StudioTheme {
                    SettingsScreen(current, persistentListOf(), { next ->
                        current = next
                        changed(next)
                    }, {}, {})
                }
            }
            view.layoutParams =
                view.layoutParams.apply {
                    width = WIDTH
                    height = HEIGHT
                }
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            view.layout(ZERO, ZERO, WIDTH, HEIGHT)
            frames.advance(FRAME_MS)
            check((view.getChildAt(ZERO) as ViewRootForTest).semanticsOwner, frames)
        }
    }

    private fun SemanticsOwner.interfaceSlider(): SemanticsNode =
        assertNotNull(
            rootSemanticsNode.find {
                "Interface" in
                    it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            },
        )

    private fun SemanticsNode.find(predicate: (SemanticsNode) -> Boolean): SemanticsNode? =
        if (predicate(this)) this else children.firstNotNullOfOrNull { it.find(predicate) }

    private fun SemanticsNode.isAutoSendRow(): Boolean {
        val labels = config.getOrNull(SemanticsProperties.Text).orEmpty()
        return labels.any { it.text == "Auto-send" } && SemanticsActions.OnClick in config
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
private const val MUTED = 0f
private const val FULL_VOLUME = 1f
private const val INTERFACE_LEVEL = 0.2f
private const val VOICE_LEVEL = 0.4f
private const val AMBIENCE_LEVEL = 0.7f
private const val LARGER_TEXT = 2
