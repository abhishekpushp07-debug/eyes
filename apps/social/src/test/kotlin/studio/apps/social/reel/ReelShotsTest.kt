package studio.apps.social.reel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.persistentSetOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.ENGLISH
import studio.apps.social.reel.ReelSamples.ref
import studio.apps.social.rememberWords
import studio.apps.social.spokenIn
import studio.media.video.fake.FakePlayback
import studio.media.video.fake.FakeVideoEngine
import studio.ui.kit.Studio
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
internal class ReelShotsTest {
    private var now = 0L
    private val film = ReelSamples.film()
    private val acts = ReelActs(open = { _, _ -> }, keep = { _, _ -> }, leave = {})

    @Test
    fun playing() = shoot("playing", playing = true) { play() }

    @Test
    fun heldOnTheFrameWithTheWatch() = shoot("held", 42)

    @Test
    fun aKeptPicture() = shoot("kept", 42, reel = ReelSamples.reel().copy(kept = persistentSetOf(12, 42)))

    @Test
    fun withoutADecoderTheStripTellsTheSame() = shoot("strip", 70, decoders = 0)

    @Test
    fun aClipThatFails() = shoot("failed", 55) { fail("no file") }

    @Test
    fun posterOnly() = picture("poster", ReelLook(ReelSamples.reel(film = null), null, null, false))

    @Suppress("LongParameterList")
    private fun shoot(
        name: String,
        frame: Int? = null,
        decoders: Int = 1,
        playing: Boolean = false,
        reel: ReelFace = ReelSamples.reel(),
        change: FakePlayback.() -> Unit = {},
    ) {
        val clip = FakeVideoEngine({ now }, decoders).open(film.ref())
        val hand = ReelHand(film, clip)
        clip.change()
        now += 2_200
        if (frame == null) hand.read() else hand.to(frame)
        picture(name, ReelLook(reel, hand, clip, playing))
    }

    private fun picture(
        name: String,
        look: ReelLook,
    ) {
        Shot.matrix(
            "social-reel-$name",
            scales = listOf(1f, ShotConfig.ACCESSIBLE_FONT),
            devices = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall),
        ) {
            spokenIn(ENGLISH) {
                Box(Modifier.background(Studio.colors.surface0)) {
                    ReelPage(look, rememberWords(), acts) { asset, modifier -> ReelSamples.Painted(asset, modifier) }
                }
            }
        }
    }
}
