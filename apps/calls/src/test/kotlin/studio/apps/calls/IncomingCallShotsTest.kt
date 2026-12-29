package studio.apps.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.CallRole
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class IncomingCallShotsTest {
    private val contact = Ring(CallSample.ravi, video = false, CallSample.offer, fuse = RingFuse(HALF, null))
    private val stranger = Ring(CallSample.stranger, video = false, RingOffer())
    private val long =
        contact.copy(caller = CallSample.longName)

    @Test
    fun contact() = shot("call-in-contact", ShotConfig.PhoneTall.copy(dark = true), contact)

    /** The room is dark on a light phone, so both pictures are the same. */
    @Test
    fun light() = shot("call-in-contact", ShotConfig.PhoneTall, contact)

    @Test
    fun strangerWithoutAnEnd() = shot("call-in-stranger", ShotConfig.PhoneSmall, stranger)

    @Test
    fun messages() = shot("call-in-messages", ShotConfig.PhoneTall, contact, play = { press(CallRole.Message) })

    @Test
    fun largeWordsOnASmallPhone() {
        val config = ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)
        shot("call-in-large", config, contact)
        shot("call-in-large-name", config, long)
    }

    /** The brightest film there can be: every word on it still has to be read. */
    @Test
    fun film() = shot("call-in-film", ShotConfig.PhoneTall, contact.copy(video = true), film = { white() })

    @Composable
    private fun white() = Box(Modifier.fillMaxSize().background(Color.White))

    private fun shot(
        name: String,
        config: ShotConfig,
        ring: Ring,
        film: CallFilmSlot? = null,
        play: RingHand.() -> Unit = {},
    ) {
        val hand = RingHand({}) { _, _ -> }
        hand.offer(ring.offer)
        hand.wake()
        hand.play()
        Shot.capture(name, config) { sampleCall(ring, hand, dark = config.dark, reduceMotion = true, film = film) }
    }

    private companion object {
        const val HALF = 0.5f
    }
}
