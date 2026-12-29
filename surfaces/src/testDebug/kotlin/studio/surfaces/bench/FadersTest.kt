package studio.surfaces.bench

import studio.script.model.story.LayerKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class FadersTest {
    @Test
    fun threeFastMovesEndOnTheLastOne() {
        val pull = FaderPull(100f, 164f, 328f, 72f)
        var hands = Hands()
        for (px in listOf(90f, 300f, 82f)) hands = hands.moved(LayerKind.VOICE, pull.at(px), 100f)
        assertEquals(Hands(voice = 50f), hands)
    }

    @Test
    fun nothingJumpsUnderTheThumbAndBothEndsAreInReach() {
        for (level in listOf(20f, 37f, 60f, 98f)) {
            for (start in listOf(0f, 12f, 164f, 300f, 328f)) {
                val pull = FaderPull(level, start, 328f, 72f)
                assertEquals(level, pull.at(start))
                val way = (-80..408).map { pull.at(it.toFloat()) }
                assertTrue(way.zipWithNext().all { (a, b) -> b >= a }, "a finger to the right is never quieter")
                assertTrue(way.zipWithNext().all { (a, b) -> b - a < 4f }, "no thumb is that exact: $level at $start")
                assertEquals(Hands.NONE, pull.at(start - 330f))
                assertEquals(Hands.FULL, pull.at(start + 330f))
            }
            val middle = FaderPull(level, 164f, 328f, 72f)
            assertEquals(listOf(Hands.NONE, Hands.FULL), listOf(middle.at(0f), middle.at(328f)))
        }
    }

    @Test
    fun aDoubleTapGoesAndComesBackToTheFormerLevel() {
        val set = Hands(voice = 63f)
        val gone = set.toggled(LayerKind.VOICE)
        assertEquals(Hands.NONE, gone.voice)
        assertEquals(63f, gone.toggled(LayerKind.VOICE).voice)
        val pulled = set.moved(LayerKind.VOICE, 30f, 63f).moved(LayerKind.VOICE, 0f, 63f)
        assertEquals(63f, pulled.toggled(LayerKind.VOICE).voice, "a pull to the ground is taken back the same way")
        assertEquals(100f, gone.toggled(LayerKind.ROOM).toggled(LayerKind.ROOM).room, "each fader has its own")
        assertEquals(100f, Hands(room = 0f).toggled(LayerKind.ROOM).room)
    }

    @Test
    fun theReaderMovesInTensAndNeverComesBackToAWhisper() {
        var hands = Hands(voice = 57f)
        hands = hands.stepped(LayerKind.VOICE, 67f)
        assertEquals(70f, hands.voice)
        repeat(9) { hands = hands.stepped(LayerKind.VOICE, hands.voice - 10f) }
        assertEquals(Hands.NONE, hands.voice)
        assertEquals(Hands.FULL, hands.toggled(LayerKind.VOICE).voice)
        assertEquals(Hands.FULL, hands.stepped(LayerKind.VOICE, 400f).voice)
    }

    @Test
    fun theFogIsGoneWithTheVoiceAndLiftsBeforeIt() {
        assertEquals(0f, Hands(voice = 0f).fog())
        assertTrue(Hands().fog() > 0.8f)
        assertTrue(Hands(voice = 50f).fog() < 0.25f && Hands(voice = 50f).ink(LayerKind.VOICE) == 0.5f)
    }
}
