@file:Suppress("MagicNumber") // Heights of phones.

package studio.surfaces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.hearing.HearingActs
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.STRIP
import studio.surfaces.hearing.hearing
import kotlin.test.assertEquals

/** Whoever needs large letters sees the room too, wherever the page has its place below it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class RoomPlaceTest {
    @Test
    fun theRoomStandsWhereverThereIsPlaceForIt() {
        for ((height, letters) in listOf(568 to 1f, 640 to 1.3f, 915 to 1.5f, 915 to 2f)) {
            assertEquals(STRIP.toFloat(), room(height, letters), "$height at $letters")
        }
    }

    /** One line of it is left where the record, his words and his table need the rest. */
    @Test
    fun itFoldsWhereThePageNeedsThePlace() {
        for ((height, letters) in listOf(568 to 1.5f, 568 to 2f, 640 to 2f, 400 to 1f)) {
            val left = room(height, letters)
            assertEquals(true, left < STRIP, "$height at $letters: $left")
        }
    }

    /** How high the room is that a reader finds at the head of the page. */
    private fun room(
        height: Int,
        letters: Float,
    ): Float {
        val state = HearingState(lines.size).apply { table.has(papers) }
        state.pen.stopped = true
        val spoken = hearingRoom.spoken(HearingWords.ENGLISH.lexicon)
        var high = 0f
        spokenScreen({
            CompositionLocalProvider(LocalDensity provides Density(1f, letters)) {
                hearingDesk {
                    Box(Modifier.size(360.dp, height.dp)) {
                        hearing(smallSheet, hearingRoom, state, HearingActs({ _, _, _ -> }, {}))
                    }
                }
            }
        }) {
            advance(32)
            high = nodes().first { it.description == spoken }.boundsInRoot.height
        }
        return high
    }
}
