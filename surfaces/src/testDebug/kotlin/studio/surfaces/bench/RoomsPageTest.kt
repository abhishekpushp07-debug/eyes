package studio.surfaces.bench

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.words.P62Words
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
    private val desks = listOf(office, officeAgain, garage).map { BenchDesk(it.bench, 8_000L) }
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
            desks[2].reel.move(12_000L)
            pause(50)
            assertEquals(8_000L to 12_000L, opened.last().second.places)
            desks[0].reel.move(3_000L)
            pause(50)
            assertEquals(3_000L to 12_000L, opened.last().second.places)
        }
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
            opened
                .last()
                .second.broken.value = true
            assertEquals(1 to 0, said(hum) to said(key))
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
