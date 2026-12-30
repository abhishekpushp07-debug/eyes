package studio.surfaces.grounds

import android.graphics.Bitmap
import androidx.compose.ui.graphics.toArgb
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OpContext
import studio.surfaces.EpisodeChat
import studio.surfaces.ToolSession
import studio.ui.kit.tokens.ColorTokens
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** He puts a name away in the conversation of the installed chat, at the pace of the story. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SealingTest {
    @Test
    fun hisSentenceIsPutAwayBeforeHisEyesAndThenTheConversationIsThereAgain() =
        ToolSession("p72").use { phone ->
            while (phone.step.block == Block.Ended || phone.choice.prompt != ASK) {
                if (phone.step.block == Block.Ended) phone.nextEpisode() else phone.play(phone.next())
            }
            val room = phone.state.director.focus as OpContext.InThread
            EpisodeChat(phone).use { chat ->
                chat.withChat(room.id) {
                    assertFalse(drawn().envelope())
                    phone.session.intent(Intent.SetPace(Pace.NORMAL))
                    phone.session.intent(Intent.Play(Input.Choose(phone.index, NAME)))
                    val seen =
                        List(TIMES) {
                            phone.time.advance(STEP)
                            advance(STEP)
                            drawn().envelope()
                        }
                    assertTrue(seen.any { it }, "$seen")
                    assertEquals(listOf(true, false), seen.dropWhile { !it }.distinct(), "it comes once and goes")
                }
            }
        }

    private fun ToolSession.next(): Input {
        val offer =
            step.world.pending.offers.keys
                .firstOrNull()
        if (offer != null) return Input.PinIt(offer)
        return Input.Choose(index, choice.options.indexOfFirst { it.result == ChoiceResult.RIGHT }.coerceAtLeast(NAME))
    }

    /** The front of an envelope has a colour that nothing else has at the foot of a conversation. */
    private fun Bitmap.envelope() = getPixel(width / HALF, height - LOW) == ColorTokens.Light.paper.toArgb()

    private companion object {
        const val ASK = "Put a name in the drawer."
        const val NAME = 0
        const val HALF = 2
        const val LOW = 150
        const val STEP = 100L
        const val TIMES = 60
    }
}
