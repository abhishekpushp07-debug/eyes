package studio.surfaces

import androidx.compose.runtime.Composable
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ThreadDef
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.surfaces.channel.ChannelWay
import studio.surfaces.channel.channelSheet
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

private const val PROMPT = "Tell Tove where the spare key is."
private const val SHORT = "Under the third pot."
private const val LONG =
    "The spare key is under the third pot on the jetty, beside the dead lemon tree. Take the last tram, and don't ring."

@Suppress("MagicNumber") // A narrow phone in dp.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChannelSheetShotsTest {
    /** The same evening with a name that is longer than a narrow phone. */
    private fun TitlePack.renamed(): TitlePack {
        val name = "Tove Lindqvist-Aaltonen from the laundry"
        val people = cast.contacts.map { if (it.id == ContactId("tove")) Contact(it.id, name) else it }
        val threads = cast.threads.map { if (it.title == "Tove") it.named(name) else it }
        return copy(cast = Cast(people, threads))
    }

    private fun ThreadDef.named(name: String) = ThreadDef(id, written, kind, name, host, members)

    @Test
    fun twoWaysAndFourOnANarrowPhone() {
        KeyEvening().use { evening ->
            val two = listOf(ChannelWay(evening.chat, "Talk"), ChannelWay(evening.told, "In person"))
            val papa = ChannelWay(Target.Thread(ThreadId("papa")), "Talk")
            val four = listOf(two.first(), ChannelWay(evening.sms, "Texts"), papa, two.last())
            val short = evening.face()
            val long = evening.face(evening.phone.title.renamed())
            for (dark in listOf(false, true)) {
                for (scale in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                    val config = ShotConfig(360, 640, dark = dark, fontScale = scale)
                    page("channel-two", config) { channelSheet(PROMPT, SHORT, two, short) {} }
                    page("channel-four", config) { channelSheet(PROMPT, LONG, four, long) {} }
                }
            }
        }
    }

    private fun page(
        name: String,
        config: ShotConfig,
        content: @Composable () -> Unit,
    ) = Shot.capture(name, config) { StudioTheme(dark = config.dark, reduceMotion = true, content = content) }
}
