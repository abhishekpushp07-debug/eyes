package studio.ui.phone

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.ViewState
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.kit.icons.Icons
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalPhoneFrame
import studio.ui.phone.shell.PhoneFrameTag
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class StoryPhoneTest {
    // Keep the conversation uncovered during the gap before its next delivery.
    private val firstDelivery = Op.Say(sender, Body.Text("Incoming"))
    private val program = NoticeProgram(listOf(Op.Enter(chat), firstDelivery, firstDelivery), true)
    private val released = mutableListOf<Int>()

    @Test
    @Config(qualifiers = "mdpi")
    fun clockQuestionAndToolClearTheSystemBarsAndCornerCamera() {
        checkInsets(camera = false, navigation = THREE_BUTTONS)
        checkInsets(camera = true, navigation = NAVIGATION)
    }

    private fun checkInsets(
        camera: Boolean,
        navigation: Int,
    ) {
        val incoming = Op.Say(sender, Body.Text("Incoming"), StoryInstant(MORNING))
        val script = NoticeProgram(listOf(Op.Enter(chat), incoming, Op.Ask(QUESTION)), follow = true)
        script.session(delayedQuestion(script.episode, chat.id)).use { time ->
            val owner = time.director
            time.advanceUntilIdle()
            owner.intent(
                Intent.Unlock(
                    owner.state.value.director.notices
                        .single(),
                ),
            )
            time.advanceUntilIdle()
            val plugins = Plugins(listOf(Inbox), listOf(Fallback))
            val installed = PhoneInstallation(owner, script.title, plugins, time.clock) { Handle() }
            withShell({
                StudioTheme(reduceMotion = true) { StoryPhone(installed, { null }, {}, {}) }
                phoneInsets(camera, navigation)
            }) { view ->
                view.checkGround(navigation, if (camera) NOTCH else STATUS)
                val sheet = view.shellNodes()
                val button = sheet.single { it.config.contains(SemanticsActions.OnClick) }
                assertFalse(button.boundsInRoot.isEmpty)
                assertTrue(button.boundsInRoot.bottom <= view.height - navigation)
                val dismiss = sheet.single { it.config.contains(SemanticsActions.Dismiss) }
                assertTrue(dismiss.config[SemanticsActions.Dismiss].action?.invoke() == true)
                view.settleShell()
                view.checkClearance(camera, navigation)
                view.checkGround(navigation, if (camera) NOTCH else STATUS)
            }
        }
    }

    private fun ComposeView.checkClearance(
        camera: Boolean,
        navigation: Int,
    ) {
        val nodes = shellNodes()
        val clock =
            nodes
                .single {
                    it.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.singleOrNull()
                        ?.text == "06:00"
                }.boundsInRoot
        assertFalse(clock.isEmpty)
        assertTrue(clock.top >= if (camera) NOTCH else STATUS)
        if (camera) assertTrue(clock.left >= CUTOUT)
        val prompt = nodes.single { it.noticeDescription() == "Find" }
        assertTrue(prompt.config.contains(SemanticsActions.OnClick))
        assertTrue(prompt.boundsInRoot.top >= clock.bottom)
        if (camera) assertTrue(prompt.boundsInRoot.left >= CUTOUT)
        val home = nodes.single { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Home" }
        assertEquals((height - navigation).toFloat(), home.boundsInRoot.bottom)
    }

    @Test
    fun anUnnamedExplicitPlaceRendersItsEventAsNarration() {
        val place = PlaceId("unknown-place")
        val event = Op.Sys(SysEvent("note", mapOf("text" to "", "body" to "Footsteps")))
        val call = Op.Sys(SysEvent("call.ended", mapOf("label" to "Call", "who" to "Jo", "dur" to " ", "note" to "")))
        // A waiting chat leaves the scene readable. The fixture's default terminal dialog would cover it.
        val rows = listOf(Op.Scene(place, listOf(BEAT)), event, call, Op.Enter(chat), Op.Ask(QUESTION))
        val source = NoticeProgram(rows, follow = true)
        source.session().use { time ->
            time.advanceUntilIdle()
            val plugins = Plugins(listOf(Inbox), listOf(Fallback))
            val installed = PhoneInstallation(time.director, source.title, plugins, time.clock) { Handle() }
            withShell({ StudioTheme(reduceMotion = true) { StoryPhone(installed, { null }, {}, {}) } }) { view ->
                val text = view.shellText()
                assertTrue(BEAT in text)
                assertTrue("Footsteps" in text)
                assertTrue("Call ended · Jo" in text)
                assertFalse(place.value in text)
            }
        }
    }

    @Test
    fun sceneNoticeOpensTheRequestedThreadBeforeItsDialog() {
        checkScene(reduced = false)
        val original = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(LARGE_TYPE)
            checkScene(reduced = true)
        } finally {
            RuntimeEnvironment.setFontScale(original)
        }
    }

    @Test
    fun permissionDialogNamesTheRequestingAppAndShowsItsPermission() {
        val request = Op.Sys(SysEvent("perm.request", mapOf("app" to "Messages", "perms" to "Read notifications")))
        val script = NoticeProgram(listOf(Op.Enter(chat), request, Op.Ask(QUESTION)), follow = true)
        script.session().use { time ->
            val owner = time.director
            time.advanceUntilIdle()
            val notice =
                owner.state.value.director.notices
                    .single()
            owner.intent(Intent.Unlock(notice))
            time.advanceUntilIdle()
            val plugins = Plugins(listOf(Inbox), listOf(Fallback))
            val installed = PhoneInstallation(owner, script.title, plugins, time.clock) { Handle() }
            val frames = mutableListOf<PhoneFrameTag>()
            withShell({
                CompositionLocalProvider(LocalPhoneFrame provides { if (it != null) frames += it }) {
                    StudioTheme(reduceMotion = true) { StoryPhone(installed, { null }, {}, {}) }
                }
            }) { view ->
                assertEquals(PhoneFrameTag.Surface.DIALOG, frames.first().surface)
                val nodes = view.shellNodes()
                assertTrue(nodes.any { it.config.getOrNull(SemanticsProperties.PaneTitle) == "Messages" })
                assertTrue(view.shellText().any { "Read notifications" in it && "Wait" in it })
                assertFalse("Alerts" in view.shellText())
            }
        }
    }

    private fun checkScene(reduced: Boolean) {
        val source = NoticeProgram(listOf(Op.Narrate(listOf(BEAT)), Op.Enter(chat), Op.Ask(QUESTION)), true)
        source.session().use { time ->
            val owner = time.director
            time.advanceUntilIdle()
            val waiting = owner.state.value.director
            assertNotNull(waiting.scene)
            assertEquals(DirectorMode.WAITING_FOCUS, waiting.mode)
            val plugins = Plugins(listOf(Inbox), listOf(Fallback))
            val installed = PhoneInstallation(owner, source.title, plugins, time.clock) { Handle() }
            withShell({ StudioTheme(reduceMotion = reduced) { StoryPhone(installed, { null }, {}, {}) } }) { view ->
                if (reduced) view.resizeShell(SMALL_WIDTH, SMALL_HEIGHT)
                view.settleShell(SETTLE)
                assertFalse("Wait" in view.shellText())
                val notice = view.shellNodes().single { it.noticeDescription()?.contains("Jo") == true }
                val beat =
                    view.shellNodes().single { node ->
                        node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == BEAT } == true
                    }
                assertTrue(beat.boundsInRoot.top >= notice.boundsInRoot.bottom)
                assertFalse(beat.boundsInRoot.isEmpty)
                assertTrue(notice.config[SemanticsActions.OnClick].action?.invoke() == true)
                time.advance(NOW)
                view.settleShell(SETTLE)
                time.advance(NOW)
                view.settleShell()
                val arrived = owner.state.value
                assertNull(arrived.director.scene)
                assertEquals(chat.id, arrived.viewState.openThread)
                assertTrue(arrived.director.notices.isEmpty())
                assertTrue("Wait" in view.shellText())
            }
        }
    }

    @Test
    @Config(qualifiers = "mdpi")
    fun theOpeningAndThePermissionDialogReachTheEdgesOfTheGlass() {
        val request = Op.Sys(SysEvent("perm.request", mapOf("app" to "Messages")))
        NoticeProgram(listOf(Op.Enter(chat), request, Op.Ask(QUESTION)), follow = true).run {
            session().use { time ->
                val owner = time.director
                time.advanceUntilIdle()
                val plugins = Plugins(listOf(Inbox), listOf(Fallback))
                val installed = PhoneInstallation(owner, title, plugins, time.clock) { Handle() }
                withShell({
                    StudioTheme { StoryPhone(installed, { null }, {}, {}) }
                    phoneInsets(camera = false)
                }) { view ->
                    repeat(SETTLE) {
                        view.settleShell(1)
                        view.checkGround()
                    }
                    owner.intent(
                        Intent.Unlock(
                            owner.state.value.director.notices
                                .single(),
                        ),
                    )
                    time.advanceUntilIdle()
                    view.settleShell(SETTLE)
                    assertTrue(view.shellText().any { "Wait" in it })
                    view.checkGround()
                }
            }
        }
    }

    @Test
    fun lockHidesRestoredThreadUntilUnlockAndReleasesItsServicesOnce() {
        program.session().use { time ->
            val owner = time.director
            owner.intent(Intent.View(ViewState(route = "app/" + app.value, openThread = chat.id)))
            time.advanceUntilIdle()
            val plugins = Plugins(listOf(Inbox), listOf(Fallback))
            val installed = PhoneInstallation(owner, program.title, plugins, time.clock) { Handle() }
            withShell({ StoryPhone(installed, { null }, {}, {}) }) { view ->
                assertFalse(THREAD in view.shellText())
                owner.intent(
                    Intent.Unlock(
                        owner.state.value.director.notices
                            .single(),
                    ),
                )
                time.advance(NOW)
                view.settleShell()
                time.advance(NOW)
                view.settleShell()
                assertTrue(THREAD in view.shellText())
                assertTrue(released.isEmpty())
                assertEquals(chat.id, owner.state.value.viewState.openThread)
            }
            assertEquals(listOf(HANDLE), released)
        }
    }

    private inner class Handle : PlaybackServices {
        override fun close() {
            released.add(HANDLE)
        }
    }

    private object Inbox : AppPlugin {
        override val kind = "chat"
        override val defaultIcon get() = Icons.Phone
        override val labelKey = "inbox"

        override fun badge(state: SessionState): Int = state.director.notices.size

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            BasicText(if (route.thread == chat.id) THREAD else "Inbox")
        }
    }

    private object Fallback : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    private companion object {
        const val NOW = 0L
        const val MORNING = 360L
        const val THREE_BUTTONS = 48
        const val BEAT = "Later"
        const val LARGE_TYPE = 1.3f
        const val SMALL_WIDTH = 360
        const val SMALL_HEIGHT = 640
        const val QUESTION = 0
        const val SETTLE = 48
        const val HANDLE = 1
        const val THREAD = "Restored conversation"
    }
}
