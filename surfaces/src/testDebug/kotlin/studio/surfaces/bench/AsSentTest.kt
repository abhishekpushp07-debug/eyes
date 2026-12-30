package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.bench.Bench
import studio.engine.bench.Bench.Mix
import studio.script.model.Words
import studio.script.model.story.SoundTable
import studio.script.model.words.P62Words
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.spokenScreen
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The recording as it was sent: a new question begins with it, and one key brings it back. Place and pin stay the player's. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AsSentTest {
    private val audio = QuietAudio(BenchFixture.TONE)
    private val desk = BenchDesk(BenchFixture.bench, BenchFixture.CUT)

    @Before fun aPhoneThatCanBeHeard() = loudPhone()

    @Test
    fun aNewQuestionBeginsWithTheWholeRecordingAndTheSameOneChangesNothing() {
        val memory = BenchMemory()
        val left = Hands(voice = 30f, behind = 0f, turn = -100)
        memory.begin(3, desk)
        desk.set(left)
        desk.pin()
        memory.begin(3, desk)
        assertEquals(left, desk.hands, "after a wrong answer, another app or a locked phone")
        memory.begin(4, desk)
        assertEquals(Hands(), desk.hands)
        assertEquals(BenchFixture.CUT to BenchFixture.CUT, desk.reel.placeMs to desk.mark.pinMs)
        desk.set(left)
        for (question in listOf(4, 3)) memory.begin(question, desk)
        assertEquals(left, desk.hands)
    }

    /** It comes where nothing else is. On the smallest phone, with large letters and in every language nothing moves for it. */
    @Test
    fun oneKeyBringsItBackAndNothingMakesRoomForIt() {
        val forms = mapOf(Bench.Form.MOMENT to Hands(behind = 40f), Bench.Form.SIDE to Hands(voice = 40f, turn = -30))
        for ((form, left) in forms) {
            for ((scale, language) in letters) {
                val name = Words.of(language).text(P62Words.AS_SENT)
                val seen = "$form, $language at $scale"
                small(form, scale, language) {
                    desk.pin()
                    val before = others(name)
                    assertEquals(0, count(name), "$seen: nothing was changed")
                    desk.set(left)
                    val key = nodes().single { it.description == name }.boundsInRoot
                    assertTrue(key.width >= 48f && key.height >= 48f, "$seen: $key")
                    assertTrue(key.top >= 0f && key.right <= 360f, "$seen: $key")
                    assertEquals(before, others(name), seen)
                    touch(listOf(key.center))
                    assertEquals(Hands() to Mix(), desk.hands to audio.mix, seen)
                    assertEquals(listOf(0, before), listOf(count(name), others(name)), seen)
                    assertEquals(BenchFixture.CUT to BenchFixture.CUT, desk.reel.placeMs to desk.mark.pinMs, seen)
                }
            }
        }
    }

    @Test
    fun theReaderHasItAndAFingerBesideItStillHoldsTheStrip() =
        small(Bench.Form.MOMENT, 1f, "en") {
            desk.set(Hands(voice = 0f))
            val key = nodes().single { it.description == "Put it back as it was sent" }
            val low = key.boundsInRoot.bottomCenter + Offset(0f, 8f)
            touch(listOf(low, low - Offset(20f, 0f), low - Offset(60f, 0f)), restMs = 200)
            assertTrue(desk.reel.placeMs > BenchFixture.CUT, "the strip went with the finger")
            assertTrue(key.clickable)
            key.activate()
            assertEquals(Hands(), desk.hands)
        }

    private fun SpokenScreen.count(name: String) = nodes().count { it.description == name }

    private fun SpokenScreen.others(name: String) = nodes().filter { it.description != name }.map { it.boundsInRoot }

    private val letters = listOf(1f, 1.5f, 2f).flatMap { scale -> listOf("en", "hi", "hi-Latn").map { scale to it } }

    private fun small(
        form: Bench.Form,
        scale: Float,
        language: String,
        play: SpokenScreen.() -> Unit,
    ) = spokenScreen({
        CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.size(360.dp, 640.dp)) {
                    val phone = BenchFixture.phone({ _, _ -> audio })
                    benchWords(language) { askedBench(desk, phone, form, SoundTable(emptyList(), knownHours)) {} }
                }
            }
        }
    }, play)
}
