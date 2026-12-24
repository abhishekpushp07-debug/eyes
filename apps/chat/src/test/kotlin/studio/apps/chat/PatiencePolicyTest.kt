package studio.apps.chat

import android.graphics.Bitmap
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.thread.sessionHeader
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.PlayerPin
import studio.kernel.AppId
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.PhoneNavigator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PatiencePolicyTest : ProofSessionFixture() {
    @Test
    fun aTitleCanHideTheLostPipWithoutChangingTheActiveQuestion() =
        exercise { time, _ ->
            val session = time.director
            val before = assertNotNull(session.state.value.interaction).patienceLeft
            compareHeaders(session, equal = true)
            val saved = PlayerPin(context.id, session.anchorLine(), EPISODE)
            session.intent(Intent.Play(Input.SavePin(saved.thread, saved.seq)))
            time.advanceUntilIdle()
            session.intent(Intent.Play(Input.Present(QUESTION, saved)))
            time.advanceUntilIdle()
            assertNull(session.state.value.lastRejection)
            val remaining = assertNotNull(session.state.value.interaction).patienceLeft
            assertEquals(assertNotNull(before).dec(), remaining)
            compareHeaders(session, equal = false)
            assertEquals(remaining, assertNotNull(session.state.value.interaction).patienceLeft)
        }

    private fun compareHeaders(
        session: TitleSession,
        equal: Boolean,
    ) {
        val shown = header(session, visible = true)
        val hidden = header(session, visible = false)
        try {
            assertEquals(equal, hidden.sameAs(shown))
        } finally {
            shown.recycle()
            hidden.recycle()
        }
    }

    private fun header(
        session: TitleSession,
        visible: Boolean,
    ): Bitmap {
        val pack = title(showPatience = visible)
        val app =
            pack.cast.threads
                .single()
                .host
        val plugin = ChatPlugin.fromManifest(app, ChatKind.CHAT, pack.cast.threads)
        val style = sampleStyle(dark = true)
        var result: Bitmap? = null
        SessionPhoneHost(session, pack, Routes, Unit) {}.use { host ->
            withConversation(ChatViewport(height = HEIGHT), {
                StudioTheme(dark = true, reduceMotion = true) { plugin.sessionHeader(host, context.id, style) }
            }) { view ->
                view.layoutChat()
                assertTrue(view.visibleLabels().isNotEmpty())
                result = view.captureChat()
            }
        }
        return assertNotNull(result)
    }

    private object Routes : PhoneNavigator<ChatRoute, String> {
        override fun push(route: ChatRoute) = Unit

        override fun back() = Unit

        override fun home() = Unit

        override fun open(
            app: AppId,
            route: ChatRoute,
        ) = Unit

        override fun showSurface(request: String) = Unit
    }

    private companion object {
        const val HEIGHT = 64
    }
}
