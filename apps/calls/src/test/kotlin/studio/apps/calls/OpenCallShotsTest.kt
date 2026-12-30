package studio.apps.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.call.CallErrand
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class OpenCallShotsTest {
    /** A clock that runs is never the same in two pictures. */
    private val spoken = CallSample.speaks.copy(time = CallSample.waits.time)
    private val calling = Talk(CallSample.ravi, Talk.Phase.Calling)

    private val tape = CallErrand("Where does the recording stop, before or after the bell?", "TAPE") {}

    @Test
    fun calling() = shot("call-open-calling", calling)

    @Test
    fun herTurn() = shot("call-open-hers", spoken)

    @Test
    fun myTurn() = shot("call-open-mine", CallSample.waits)

    @Test
    fun aChoiceOverTheCall() = shot("call-open-choice", CallSample.asks)

    @Test
    fun aThingToShow() = shot("call-open-show", CallSample.wants.copy(answerIn = CallSample.halfGone))

    @Test
    fun aThingInHisHand() {
        val seen = CallSample.wants.copy(video = true)
        shot("call-open-show-held", seen, play = {
            turn(seen.turn)
            things.pick(CallSample.key)
        })
    }

    @Test
    fun ended() = shot("call-open-ended", CallSample.ended)

    @Test
    fun lapse() {
        val time = CallSample.lapses.time
        shot(
            "call-open-lapse",
            CallSample.lapses.copy(time = time.copy(fromMs = time.at(time.overMs / HALF), stands = true)),
        )
    }

    /** What was said before, over the picture. */
    @Test
    fun earlier() = shot("call-open-earlier", spoken, play = { read(earlier = true) })

    @Test
    fun withoutAClock() = shot("call-open-untimed", spoken.copy(untimed = true))

    @Test
    fun largeWordsOnASmallPhone() {
        val large = ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)
        shot("call-open-large", CallSample.asks, large)
        shot("call-open-large-look", CallSample.sends, large, errand = tape)
        shot("call-open-large-mine", CallSample.waits.copy(caller = CallSample.longName), large)
    }

    /** The brightest film there can be: every word on it still has to be read. */
    @Test
    fun film() = shot("call-open-film", CallSample.asks, film = { Box(Modifier.fillMaxSize().background(Color.White)) })

    private companion object {
        const val HALF = 2
    }

    private fun shot(
        name: String,
        talk: Talk,
        config: ShotConfig = ShotConfig.PhoneTall,
        film: CallFilmSlot? = null,
        errand: CallErrand? = null,
        play: TalkHand.() -> Unit = {},
    ) {
        val hand = TalkHand({}) { _, _ -> }
        hand.play()
        Shot.capture(name, config) { sampleTalk(talk, hand, reduceMotion = true, film = film, errand = errand) }
    }
}
