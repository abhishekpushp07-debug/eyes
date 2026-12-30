package studio.surfaces.bench

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundMark
import studio.script.model.words.P62Words
import studio.surfaces.activate
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class RoomsPageTest {
    private val desks = listOf(office, officeAgain, garage).map { BenchDesk(it.bench) }
    private val desk = RoomsDesk(desks.first())
    private val opened = mutableListOf<Pair<AssetId, QuietTurns>>()
    private val said = mutableListOf<Target>()
    private val phone = roomsPhone { _, _, other, _ -> QuietTurns().also { opened += other.note to it } }

    private fun page(
        others: List<BenchDesk> = desks.drop(1),
        play: FingerScreen.() -> Unit,
    ) = fingerScreen({ roomsPage(desk, others.toPersistentList(), phone, ::sentBy) { said += it } }, play)

    /** The key that answers lies at the bottom, in the middle. */
    private fun FingerScreen.answer(waits: Long = 450) {
        pause(waits)
        down(180f, 604f)
        up(180f, 604f)
        pause(100)
    }

    @Test
    fun theKeyAnswersWithTheRecordingThatIsBesideThisOne() =
        page {
            answer()
            assertEquals(emptyList(), said, "before a choice there is no key")
            desk.choose(desks[2])
            pause(100)
            answer(waits = 0)
            assertEquals(emptyList(), said, "a finger that was on its way when the key came")
            answer()
            desk.choose(desks[1])
            pause(100)
            answer()
            assertEquals(listOf<Target>(Target.File(garage.bench.note), Target.File(officeAgain.bench.note)), said)
        }

    @Test
    fun whoeverListensGoesOnListeningToTheNewOneAndNobodyElseHearsAnything() {
        desk.choose(desks[1])
        page {
            assertNull(desk.heard, "nothing sounds by itself")
            desk.press()
            pause(50)
            assertEquals(Heard.HERE, desk.heard)
            opened
                .last()
                .second.heard.value = 1
            pause(50)
            assertEquals(Heard.OTHER, desk.heard)
            desk.choose(desks[1])
            desk.choose(desks[2])
            pause(100)
            assertEquals(listOf(officeAgain, garage).map { it.bench.note }, opened.map { it.first })
            assertEquals(listOf(false, true), opened.map { it.second.open })
            assertEquals(Heard.HERE, desk.heard, "it goes on, from this recording")
            desk.press()
            pause(50)
            assertNull(desk.heard)
            desk.choose(desks[2])
        }
        page { assertNull(desk.heard, "coming back is no wish to hear") }
        assertFalse(opened.any { it.second.open }, "and leaving ends every sound")
    }

    @Test
    fun theSoundGoesWithTheFingers() {
        desk.choose(desks[2])
        page {
            desk.reel(desks[2]).move(12_000L)
            pause(50)
            assertEquals(10_000L to 12_000L, opened.last().second.places)
            desk.reel(desks[0]).move(5_000L)
            pause(50)
            assertEquals(5_000L to 12_000L, opened.last().second.places)
        }
    }

    /** Beside an end there would be bare ground at the seam, and the two hums would not touch. */
    @Test
    fun bothRoomsLieAtTheLineFromTheFirstMomentAndNoFingerPullsOneAway() {
        desk.choose(desks[1])
        page {
            assertEquals(listOf(10_000L, 10_000L), desks.take(2).map { desk.reel(it).placeMs })
            for ((x, end) in listOf(90f to 4_000L, 270f to 16_000L)) {
                val room = desk.reel(desks[if (x < 180f) 0 else 1])
                val far = if (end < 10_000L) 30f else -30f
                down(x, 200f)
                repeat(40) { to(x + far * (it + 1), 200f) }
                assertEquals(end, room.placeMs)
                to(x + far * 39, 200f)
                assertEquals(end + (if (far > 0) 625 else -625), room.placeMs, "the way back begins at once")
                up(x + far * 39, 200f)
                pause(50)
            }
            assertEquals(listOf(0L, 0L), desks.take(2).map { it.reel.placeMs }, "the benches stay as they were left")
        }
    }

    @Test
    fun twoRoomsMeetInALongPauseAndNotAtAnEnd() {
        fun met(
            length: Long,
            vararg voices: LongRange,
        ): Long {
            val said = voices.mapIndexed { at, it -> SoundMark("said$at", it.first, it.last, "Someone talks", 0) }
            val hum = SoundMark("hum", 0L, length, "A hum", 2)
            return SoundBench(office.bench.note, office.bench.file, length, office.bench.layers, said + hum).meetsAt()
        }
        assertEquals(9_000L, met(20_000L, 0L..7_880L, 10_120L..12_000L, 13_000L..20_000L), "the longest pause")
        assertEquals(4_000L, met(20_000L, 6_120L..20_000L), "only what lies far enough from the end counts")
        assertEquals(4_500L, met(9_000L, 0L..9_000L), "somebody talks all the time")
        val short = SoundBench(office.bench.note, office.bench.file, 9_000L, office.bench.layers, emptyList())
        assertEquals(3_000L..6_000L to 4_500L, short.meets() to short.meetsAt())
    }

    @Test
    fun aMissMarksThisRecordingAndForbidsNothing() {
        desk.choose(desks[2])
        page {
            answer()
            desks.first().missed(said.single())
            assertEquals(listOf(false, true), desks.drop(1).map(desk::wrong))
            pause(100)
            answer()
            assertEquals(2, said.size)
        }
    }

    /** No key stands there that does nothing, and the words come by themselves. */
    @Test
    fun aPhoneThatCannotPlayThemGivesTheWordsAndTakesTheKeyAway() {
        loudPhone()
        desk.choose(desks[2])
        val quiet = BenchPhone(phone.sounds, phone.rooms, phone.pictures, { false }) { BenchWords(false, false) {} }
        spokenScreen({
            benchWords { roomsPage(desk, desks.drop(1).toPersistentList(), quiet, ::sentBy) {} }
        }) {
            val hum =
                garage.bench.marks
                    .last()
                    .text
            val key = Words.of("en").text(P62Words.IN_TURN)

            fun said(words: String) = nodes().count { words in it.label }
            assertEquals(0 to 1, said(hum) to said(key))
            val turns = opened.last().second
            turns.mute.value = true
            assertEquals(1 to 1, said(hum) to said(key), "the plug was pulled: the turns run on, in words")
            assertEquals(1, said(Words.of("en").text(P62Words.MUTED)))
            turns.mute.value = false
            assertEquals(0, said(hum))
            turns.broken.value = true
            assertEquals(1 to 0, said(hum) to said(key))
            assertEquals(1, said(Words.of("en").text(P62Words.GONE)))
        }
    }

    /** Nobody has asked for words here yet, and "Aa" stands beside the two rooms as it does beside one recording. */
    @Test
    fun whoeverAsksForWordsGetsThemAndIsRidOfThemAgain() {
        loudPhone()
        desk.choose(desks[2])
        val asks =
            BenchPhone(phone.sounds, phone.rooms, phone.pictures, { false }) {
                var asked by remember { mutableStateOf<Boolean?>(null) }
                BenchWords(asked, false) { asked = it }
            }
        spokenScreen({
            benchWords { roomsPage(desk, desks.drop(1).toPersistentList(), asks, ::sentBy) {} }
        }) {
            fun hums() = nodes().count { "hum" in it.label }
            val seen =
                List(3) {
                    hums().also { nodes().single { it.description == "Show sounds in words" }.activate() }
                }
            assertEquals(listOf(0, 2, 0), seen)
        }
    }

    @Test
    fun aNameMeansOneRecording() = assertEquals(listOf("A", "B", "A (2)", "A (3)"), counted(listOf("A", "B", "A", "A")))

    @Test
    fun oneOtherRecordingNeedsNoChoosing() =
        page(desks.takeLast(1)) {
            answer()
            assertEquals(listOf<Target>(Target.File(garage.bench.note)), said)
            assertTrue(opened.single().first == garage.bench.note)
        }
}
