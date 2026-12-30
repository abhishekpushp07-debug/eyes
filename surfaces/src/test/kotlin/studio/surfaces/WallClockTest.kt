package studio.surfaces

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.surfaces.hearing.RoomPlan
import studio.surfaces.hearing.WallTime
import studio.surfaces.hearing.room
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The clock on the wall of a room in which somebody may be held only so long. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // An invented night.
internal class WallClockTest {
    @Test
    fun itSaysWhatTheHandsSay() {
        val said = listOf("05:10", "02:40", "06:00", "06:12").map { at(it).spoken(HearingWords.ENGLISH.lexicon) }
        val expected =
            listOf(
                "It is 05:10. Nell can be held until 06:00. 50 min left.",
                "It is 02:40. Nell can be held until 06:00. 3 h 20 min left.",
                "It is 06:00. The hours allowed are over.",
                "It is 06:12. The hours allowed are over.",
            )
        assertEquals(expected, said)
    }

    @Test
    fun whoeverHasNoNameIsNotNamed() {
        val said = at("05:10").copy(who = null).spoken(HearingWords.ENGLISH.lexicon)
        assertEquals("It is 05:10. The time allowed ends at 06:00. 50 min left.", said)
    }

    /** Whoever listens has the words from the clock. Whoever sees touches it, and they go when the hands move on. */
    @Test
    fun aTouchSaysItOnTheWall() {
        var time by mutableStateOf(at("05:10"))
        spokenScreen({ hearingDesk { room(interrogation, folded = false, wall = time) } }) {
            val words = time.spoken(HearingWords.ENGLISH.lexicon)
            val clock = nodes().single { it.clickable }
            assertEquals(words, clock.description)
            val before = drawn()
            clock.activate()
            assertFalse(before.sameAs(drawn()), "Nothing was written on the wall")
            assertEquals(1, nodes().count { words in it.label + it.description }, "Nobody hears it twice")
            nodes().single { it.clickable }.activate()
            assertTrue(before.sameAs(drawn()), "A second touch takes it away")
            nodes().single { it.clickable }.activate()
            time = at("05:14")
            val later = drawn()
            nodes().single { it.clickable }.activate()
            assertFalse(later.sameAs(drawn()), "The hands moved on, and what they said before is gone")
        }
    }

    @Test
    fun aRoomWithoutSuchHoursHasNoClock() =
        spokenScreen({ hearingDesk { room(interrogation, folded = false) } }) {
            assertEquals(emptyList(), nodes().filter { it.clickable })
        }

    @Test
    fun threeHoursLeft() = shoot("wall-early", at("02:40"))

    @Test
    fun elevenMinutesLeft() = shoot("wall-late", at("05:49"))

    @Test
    fun over() = shoot("wall-over", at("06:04"))

    private fun shoot(
        name: String,
        time: WallTime,
    ) {
        val _ =
            Shot.matrix(
                name,
                scales = listOf(1f, ShotConfig.ACCESSIBLE_FONT),
                devices = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall),
            ) {
                hearingDesk {
                    Column {
                        room(interrogation, folded = false, wall = time)
                        room(interrogation, folded = true, wall = time)
                        room(hearingRoom, folded = false, wall = time)
                    }
                }
            }
    }

    private fun at(clock: String) = WallTime(instant(clock), instant("06:00"), "Nell")

    private fun instant(clock: String) =
        StoryInstant(StoryDate(2028, 3, 4), checkNotNull(StoryClock.parse(clock).getOrNull()))
}
