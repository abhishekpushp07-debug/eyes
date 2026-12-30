package studio.apps.social.live

import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.HINDI
import studio.apps.social.SocialSamples
import studio.apps.social.longScreen
import studio.kernel.AssetId
import studio.script.model.StreamEffect
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class StreamShotsTest {
    @Test
    fun withTwoBeatsAndAPicture() {
        val picture: StageSlot = { _, place -> SocialSamples.Painted(AssetId("img/lamp"), place) }
        longScreen("social-live-beats") { StreamPage(RoomSamples.live, {}, stage = picture) }
    }

    @Test
    fun withoutANumberAndWithoutAPicture() {
        val dark = RoomState.Live(beats = persistentListOf("दिया बुझ जाता है।"), effect = StreamEffect.LightsDown)
        longScreen("social-live-plain", HINDI) { StreamPage(RoomFace("Beam", dark, "Ann"), {}) }
    }

    @Test
    fun over() = longScreen("social-live-ended") { StreamPage(RoomSamples.ended, {}) }

    @Test
    fun nobodyIsLive() = longScreen("social-live-idle") { StreamPage(RoomSamples.idle, {}) }
}
