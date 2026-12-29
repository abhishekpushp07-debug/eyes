package studio.surfaces.paper

import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.paper.Cut
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The disguised note leans the other way. Turned, its letters lie on those of the first note; letters of the other hand do not. */
@Suppress("MagicNumber") // Degrees and shares of the ink.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class InkFitTest {
    @Test
    fun theDisguiseComesOffWithOneTurn() {
        val turns = PLACES.map { lay("note-c", it).turn }
        assertTrue(
            turns.count { abs(it - 30f) <= 5f } == turns.size,
            "Every one asks for the same turn: $turns",
        )
    }

    @Test
    fun aCutLiesOnItselfWithoutATurn() {
        for (index in PLACES) {
            val laid = lay("note-a", index)
            assertEquals(listOf(0f, 0f, 1f, 0f), laid.run { listOf(right, down, height, turn) })
        }
    }

    private fun lay(
        other: String,
        index: Int,
    ) = runBlocking {
        HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot").use { notes ->
            val table = HandTable(notes.desk().question)
            val spots = { second: Boolean -> table.spots(second).filter { it.trait == "tail" } }
            table.lift(spots(false)[index], false)
            table.lift(spots(true)[index], true)
            val (first, second) = listOf(false, true).map { table.box(Cut("tail", it)) }
            lie(
                HandNotes.picture("note-a"),
                HandNotes.picture(other),
                first to
                    if (other ==
                        "note-a"
                    ) {
                        first
                    } else {
                        second
                    },
            ) {}
        }
    }

    private companion object {
        val PLACES = 0..7
    }
}
