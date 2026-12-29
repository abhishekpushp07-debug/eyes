package studio.surfaces.bench

import studio.engine.bench.Bench.Clarity
import studio.engine.bench.clarity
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

    /** The picture, the words and the ear say the same: what the rule calls covered lies in fog, and nothing else does. */
    @Test
    fun theFogHidesWhatTheRuleOfHearingHides() {
        val tens = (0..100 step 10).toList()
        for (voice in tens) for (room in tens) for (behind in tens) agrees(voice, room, behind, thick = 0.25f)
        for (voice in 0..100) for (level in 0..100) agrees(voice, level, 100 - level, thick = 0.212f)
    }

    private fun agrees(
        voice: Int,
        room: Int,
        behind: Int,
        thick: Float,
    ) {
        val hands = Hands(voice.toFloat(), room.toFloat(), behind.toFloat())
        for (kind in listOf(LayerKind.ROOM, LayerKind.BEHIND)) {
            val mark = BenchFixture.bench.marks.first { BenchFixture.bench.layer(it)?.kind == kind }
            val heard = BenchFixture.bench.clarity(mark, hands.mix(), 9_000L)
            if (heard == Clarity.SILENT) continue
            assertEquals(heard == Clarity.SMUDGE, hands.fog(kind) > thick, "$kind with $voice, $room, $behind")
        }
    }

    @Test
    fun twoFogsOverEachOtherAreAsThickAsTheOneThatIsMeant() {
        val hands = Hands(voice = 50f, room = 100f, behind = 20f)
        val over = hands.fog(LayerKind.ROOM)
        val beyond = hands.fogBeyond(LayerKind.BEHIND, LayerKind.ROOM)
        assertEquals(1 - hands.fog(LayerKind.BEHIND), (1 - over) * (1 - beyond), 0.0001f)
        assertEquals(0f, Hands().fogBeyond(LayerKind.BEHIND, LayerKind.ROOM))
        assertEquals(0f, Hands(voice = 0f, room = 0f).fog(LayerKind.ROOM), "nobody speaks and nothing is there")
    }
}
