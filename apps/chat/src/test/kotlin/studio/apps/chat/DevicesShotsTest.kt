package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.info.DevicesPlugin
import studio.apps.chat.info.devicesScreen
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.fail

@Suppress("MagicNumber") // A narrow phone in dp.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DevicesShotsTest {
    private fun draw(
        name: String,
        page: @Composable () -> Unit,
    ) {
        for (scale in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
            for (dark in listOf(false, true)) {
                Shot.capture(name, ShotConfig(360, 640, dark = dark, fontScale = scale)) {
                    StudioTheme(dark = dark, reduceMotion = true) {
                        CompositionLocalProvider(LocalStudioLexicon provides Words.of("en"), content = page)
                    }
                }
            }
        }
    }

    private fun DevicesFixture.page(name: String) =
        evening().use { time ->
            val host = InstalledChat(time.director, title, pack).host
            val playback = checkNotNull(host.chatPlayback())
            draw(name) { devicesScreen(host, playback) {} }
        }

    @Test
    fun oneRow() = DevicesFixture(rules = emptyList(), asked = false).page("devices-one")

    @Test
    fun fourRowsWhileTheStoryAsks() = DevicesFixture().page("devices-four")

    /** The question itself brings the page, so its words stand there. */
    @Test
    fun theQuestionBringsThePage() =
        DevicesFixture().run {
            evening().use { time ->
                val question = checkNotNull(time.director.state.value.interaction)
                val plugin = DevicesPlugin(time.director, NoCard)
                draw("devices-asked") { plugin.Surface(SurfaceRequest(plugin.kind, question), NoCard) }
            }
        }

    private object NoCard : SurfacePlugin, SurfaceHost<Target> {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = fail()

        override fun submit(target: Target) = Unit

        override fun choose(optionIndex: Int) = Unit

        override fun dismiss() = Unit
    }
}
