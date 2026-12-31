package studio.apps.calls

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What moves on the glass while it rings. A picture of one moment cannot show it. */
@Suppress("MagicNumber") // The middle and the corners of the glass.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [Config.NEWEST_SDK])
internal class RingOnGlassTest {
    private val sent = mutableListOf<RingAct>()

    private fun ringing(
        still: Boolean,
        play: CallPhone.() -> Unit,
    ) {
        val hand = RingHand({}) { act, _ -> sent += act }.apply { offer(CallSample.offer) }
        val ring = Ring(CallSample.ravi, video = false, CallSample.offer, CallSample.halfGone)
        onPhone({ sampleCall(ring, hand, reduceMotion = still) }) {
            advance(A_MOMENT)
            play()
        }
    }

    /** The receiver lies under his thumb, wherever it goes. */
    @Test
    fun theReceiverGoesWithTheThumb() {
        for (way in listOf(-A_PART, A_PART)) {
            ringing(still = true) {
                val rests = receiver()
                slide(rests, rests + way) {
                    // The first steps of a finger are not a pull yet.
                    val goes = (receiver() - rests) / way
                    assertTrue(goes in A_THIRD..ALL_OF_IT, "$goes of $way")
                }
            }
        }
        assertEquals(emptyList(), sent)
    }

    /** A tap on the receiver itself decides nothing. It shows him where it goes, and lies down again. */
    @Test
    fun aTapOnTheReceiverShowsTheWayAndDecidesNothing() {
        for (still in listOf(false, true)) {
            ringing(still) {
                val rests = receiver()
                slide(rests, rests)
                val places =
                    List(LOOKS) {
                        advance(STEP_MS)
                        receiver()
                    }
                assertTrue(places.min() < rests - NEAR, "still $still: $places after $rests")
                assertEquals(rests, places.last(), NEAR, "still $still")
            }
        }
        assertEquals(emptyList(), sent)
    }

    /** In every round of the ring. Whoever has asked his phone for stillness sees a picture that stands. */
    @Test
    fun thePictureBreathesUnlessHeWantsItStill() {
        for (still in listOf(false, true)) {
            ringing(still) {
                repeat(ROUNDS) {
                    val sizes =
                        List(LOOKS) {
                            advance(STEP_MS)
                            picture()
                        }
                    val grows = sizes.max() - sizes.min()
                    assertTrue(if (still) grows == NOTHING else grows > A_BREATH, "still $still: $sizes")
                }
            }
        }
    }

    /** The middle of the receiver, read beside its sign. */
    private fun CallPhone.receiver(): Float {
        val glass = drawn()
        val ground = glass.getPixel(EDGE, EDGE)
        val beside = glass.width / 2 - BESIDE
        val rail = node("Answer").boundsInRoot.bottom.toInt() until node("Decline").boundsInRoot.top.toInt()
        return rail.filter { glass.getPixel(beside, it) != ground }.average().toFloat()
    }

    /** How much of the glass above the rail is not dark. The words there never change. */
    private fun CallPhone.picture(): Int {
        val glass = drawn()
        val height = node("Answer").boundsInRoot.top.toInt()
        val lit = IntArray(glass.width * height)
        glass.getPixels(lit, 0, glass.width, 0, 0, glass.width, height)
        return lit.count { it != lit.first() }
    }

    private companion object {
        const val A_MOMENT = 640L
        const val STEP_MS = 96L

        /** A little more than one round. */
        const val LOOKS = 32
        const val ROUNDS = 2
        const val A_PART = 28f
        const val A_THIRD = 0.33f
        const val ALL_OF_IT = 1f
        const val NEAR = 10f
        const val A_BREATH = 500
        const val NOTHING = 0
        const val EDGE = 4
        const val BESIDE = 28
    }
}
