package studio.script.compiler.book

import org.junit.Test
import studio.script.compiler.bind.WrittenTitle
import studio.script.model.story.TimelineTable
import studio.script.model.story.WallTable
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The clock of the store runs fast. The wall says so in seconds, and the line takes it from there. */
internal class BookCamerasTest {
    @Test
    fun theWallAndTheLineShowOneTrueMinute() {
        for (seconds in listOf(FOUR, -TWO)) {
            val (wall, line) = errors("fast = $seconds")
            assertEquals(seconds * SECOND, wall)
            assertEquals(wall, -line * A_MINUTE)
        }
    }

    @Test
    fun aClockThatCannotBeTakenOverIsRefused() {
        val wrong =
            mapOf(
                "" to "The clock of \"depot-wall/store\" is right",
                "fast = 0" to "The clock of \"depot-wall/store\" is right",
                "fast = 250" to "250 seconds off, and a line counts whole minutes",
            )
        for ((written, said) in wrong) {
            val fault = title(written).season().problems.single { it.ref?.file == TimelineBook.FILE }
            assertContains(fault.message, said)
        }
    }

    private fun errors(written: String): Pair<Long, Long> {
        val pack =
            title(written)
                .season()
                .episodes
                .single()
                .pack
        val walls = assertNotNull(WallTable.TABLE.of(pack)).walls
        val store = walls.single().feeds.single { it.id == "store" }
        val clock = assertNotNull(TimelineTable.TABLE.of(pack)).clocks.single()
        return store.camera.fastMs to clock.offset.toLong()
    }

    private fun title(written: String) =
        WrittenTitle("p54")
            .change("seasons/s1/e1.bind.toml", "fast = 240" to written)
            .change("seasons/s1/e1.story", ASKED to "+ P01 | A still | The store camera, 17:14.\n$ASKED")
            .copy("title.toml", TimelineBook.FILE)
            .write(TimelineBook.FILE, BOOK)

    private companion object {
        const val FOUR = 240L
        const val TWO = 120L
        const val SECOND = 1_000L
        const val A_MINUTE = 60_000L
        const val ASKED = "? Which minutes did nobody film?"
        const val BOOK = """
[[clock]]
id = "store"
name = "Store camera"
camera = "depot-wall/store"
learned = 'message(brae, 17:40, "One of the clocks")'
[[fact]]
source = "pin(P01)"
who = "brae"
at = "07 Oct 2031 · 17:14"
clock = "store"
"""
    }
}
