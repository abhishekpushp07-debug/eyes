package studio.apps.social.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.at
import studio.apps.social.beam
import studio.apps.social.ben
import studio.apps.social.booth
import studio.apps.social.evening
import studio.apps.social.lineAt
import studio.apps.social.onScreen
import studio.apps.social.running
import studio.apps.social.said
import studio.apps.social.sampleTitle
import studio.apps.social.say
import studio.apps.social.streamApp
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.ViewState
import studio.script.model.StreamCount
import studio.script.model.StreamDef
import studio.script.model.StreamTable
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.lock.EpisodePhone
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.ShellCueOverrides
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The whole phone around the room while the evening ends. Numeric literals are scenario inputs. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class RoomAtTheEndTest {
    private val watching = listOf(StreamCount(lineAt(1), viewers = 61))
    private val pack =
        evening(
            Op.Enter(OpContext.InThread(booth)),
            Op.Sys(SysEvent("app.notice", mapOf("app" to "Beam", "text" to "Ann is live · 61 watching")), at(23, 30)),
            say(ben, "louder", 23, 31),
            say(ben, "what is that", 23, 32),
            Op.Lock("Night", true),
            streams = StreamTable(listOf(StreamDef(beam, lineAt(1), counts = watching))),
        )

    /**
     * An app draws nothing once the session has ended, so a room that still stood then would go blank under him. It cannot:
     * the phone takes every app away when it locks for the night, and the session plays on until after that.
     */
    @Test
    fun theRoomIsGoneBeforeTheEveningIsOver() = listOf(Pace.NORMAL, Pace.FAST).forEach(::ends)

    private fun ends(pace: Pace) =
        running(pack, pace) { time ->
            val session = time.director
            session.intent(Intent.View(ViewState(route = "app/" + beam.value)))
            time.advance(FRAME)
            val room = Watched(streamApp(sampleTitle, session))
            val phone =
                PhoneInstallation(session, sampleTitle, Plugins(listOf(room), listOf(Card)), time.clock) { Handle }
            var heard = false
            onScreen({ StudioTheme { EpisodePhone(phone, { null }, {}, {}, ShellCueOverrides()) } }) {
                repeat(FRAMES) {
                    time.advance(FRAME)
                    advance(FRAME)
                    heard = heard || said().any { "louder" in it }
                    if (room.stands) assertEquals(SessionStatus.PLAYING, session.state.value.status, "$pace, frame $it")
                }
            }
            assertTrue(heard, "$pace: he was in the room")
            assertFalse(room.stands, "$pace")
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        }

    private class Watched(
        private val app: AppPlugin,
    ) : AppPlugin by app {
        var stands = false
            private set

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            app.Screen(route, host)
            DisposableEffect(Unit) {
                stands = true
                onDispose { stands = false }
            }
        }
    }

    private object Handle : PlaybackServices {
        override fun close() = Unit
    }

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    private companion object {
        const val FRAME = 16L
        const val FRAMES = 800
    }
}
