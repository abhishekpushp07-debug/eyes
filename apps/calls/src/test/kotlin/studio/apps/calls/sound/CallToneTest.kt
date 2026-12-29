package studio.apps.calls.sound

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Test
import studio.engine.session.CallState
import studio.kernel.ContactId
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Haptics
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val TEN_SECONDS = 10_000L
private const val A_WHILE = 1_000L

@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("MagicNumber") // The instants at which a ring is heard.
internal class CallToneTest {
    private val orla = ContactId("orla")

    private class Heard(
        private val time: TestScope,
    ) : CallOutput {
        val sounds = mutableListOf<Pair<Long, String>>()
        val touches = mutableListOf<Long>()
        val rounds = mutableListOf<Long>()

        override fun sound(id: String) {
            sounds += time.currentTime to id
        }

        override fun touch(spec: HapticSpec) {
            assertEquals(Haptics.ring, spec)
            touches += time.currentTime
        }
    }

    private fun TestScope.ringing(
        tone: CallTone?,
        ms: Long,
        loudness: () -> Loudness = { Loudness.HEARD },
    ): Heard {
        val heard = Heard(this)
        val job = launch { tone.play(loudness, heard) { heard.rounds += currentTime } }
        advanceTimeBy(ms)
        job.cancel()
        return heard
    }

    @Test
    fun aRingComesTwiceAndThenItIsQuiet() =
        runTest {
            val heard = ringing(CallTone.RING, TEN_SECONDS)
            assertEquals(listOf(0L, 600, 3_000, 3_600, 6_000, 6_600, 9_000, 9_600), heard.sounds.map { it.first })
            assertEquals(setOf("ui.ring"), heard.sounds.map { it.second }.toSet())
            assertEquals(heard.sounds.map { it.first }, heard.touches)
            assertEquals(listOf(0L, 3_000, 6_000, 9_000), heard.rounds, "The picture breathes with each round")
        }

    @Test
    fun aStoppedRingStartsAgainFromTheBeginning() =
        runTest {
            ringing(CallTone.RING, A_WHILE)
            val back = ringing(CallTone.RING, A_WHILE)
            assertEquals(listOf(1_000L, 1_600), back.sounds.map { it.first })
        }

    @Test
    fun theOtherEndRingsWithoutShakingHisHand() =
        runTest {
            val heard = ringing(CallTone.RINGBACK, A_WHILE)
            assertEquals(setOf("ui.ringback"), heard.sounds.map { it.second }.toSet())
            assertEquals(emptyList(), heard.touches)
        }

    @Test
    fun aQuietPhoneIsAskedAtEachRing() =
        runTest {
            val modes = ArrayDeque(listOf(Loudness.HEARD, Loudness.FELT, Loudness.SILENT, Loudness.HEARD))
            val heard = ringing(CallTone.RING, 3_700) { modes.removeFirst() }
            assertEquals(listOf(0L, 3_600), heard.sounds.map { it.first })
            assertEquals(listOf(0L, 600, 3_600), heard.touches)
            assertEquals(2, heard.rounds.size, "Without a sound the picture breathes on")
        }

    @Test
    fun aCallThatIsOnOrOverMakesNoTone() =
        runTest {
            assertNull(CallState.Connected(orla, 0, null).tone)
            assertNull(CallState.Ended(orla, 52, null).tone)
            assertNull(CallState.Idle.tone)
            assertEquals(emptyList(), ringing(null, TEN_SECONDS).rounds)
        }

    @Test
    fun theLineClicksWhenItOpensAndWhenItCloses() {
        val ring = CallState.Ringing(orla)
        val dial = CallState.Dialing(orla)
        val on = CallState.Connected(orla, 0, null)
        val over = CallState.Ended(orla, 52, null)
        assertEquals("ui.unlock", clickBetween(ring, on))
        assertEquals("ui.unlock", clickBetween(dial, on))
        assertEquals("ui.lock", clickBetween(on, over))
        assertEquals("ui.lock", clickBetween(on, CallState.Idle))
        assertNull(clickBetween(ring, over), "Nobody took it")
        assertNull(clickBetween(on, on), "A call that is restored does not click")
        assertNull(clickBetween(over, ring))
    }
}
