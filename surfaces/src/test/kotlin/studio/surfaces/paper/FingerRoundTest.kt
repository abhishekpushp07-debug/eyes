package studio.surfaces.paper

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/** The same questions once by a finger on the glass and once by what a screen reader does: the save cannot tell them apart. */
@Suppress("MagicNumber") // Ways of a finger in pixels.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FingerRoundTest {
    @Test
    fun theSaveIsTheSameWhetherSomebodySeesThePaperOrHearsIt() {
        assertEquals(PaperRound.roads.map { it.first }, roads.map { it.first })
        assertEquals(played(PaperRound.roads), played(roads))
    }

    /** The save after each question. A road that changes nothing would make every comparison true. */
    private fun played(way: List<Pair<String, PaperPlay.() -> Unit>>): List<Map<String, String>> =
        PaperRound().use { round ->
            val saves = mutableListOf(round.saved)
            for ((form, road) in way) {
                val question = round.prompt?.index
                round.read(road)
                assertNotEquals(question, round.prompt?.index, "$form is still open")
                assertEquals("sent", round.heard.last(), form)
                saves += round.saved
            }
            assertNull(round.prompt)
            assertEquals(way.size, round.heard.size, "Nothing was tried twice")
            assertEquals(saves.size, saves.toSet().size, "Each answer is in the save")
            saves
        }

    private companion object {
        fun PaperPlay.drag(
            from: Offset,
            way: Offset,
        ) = touch(List(21) { lerp(from, from + way, it / 20f) })

        /** The same letter on both notes, each where it is seen. */
        fun PaperPlay.touchLetters(vararg traits: String) =
            HandNotes("note-a", "note-c", "same", *traits).use { notes ->
                val table = HandTable(notes.desk().question)
                for (trait in traits) for (note in NOTES) touch(listOf(letter(trait, note, table)))
            }

        private fun PaperPlay.letter(
            trait: String,
            note: Triple<String, String, Boolean>,
            table: HandTable,
        ): Offset {
            val (file, name, second) = note
            val window = seen(name)
            val page = HandNotes.picture(file)
            val pose = SheetPose().apply { lie(window.size, page.width.toFloat() / page.height) }
            return window.topLeft + pose.box(table.spots(second).first { it.trait == trait }.box).center
        }

        val NOTES = listOf(Triple("note-a", "Note from March", false), Triple("note-c", "Note from May", true))

        val roads: List<Pair<String, PaperPlay.() -> Unit>> =
            listOf(
                "hand" to {
                    touchLetters("tail", "cross-stroke", "dot")
                    tap("One hand")
                },
                "machine" to {
                    tap("Keep: Line gap")
                    tap("Keep: After a full stop")
                    tap("One machine")
                },
                "light" to {
                    drag(seen("Pad").center, Offset(-150f, 0f))
                    tap("Pressed into the paper: No 3864")
                    tap("Use this place")
                },
                "layers" to {
                    val rail = seen("Light behind the page")
                    drag(rail.centerLeft + Offset(8f, 0f), Offset(rail.width, 0f))
                    tap("Rubbed out: Take it back on Tuesday")
                    tap("Use this place")
                },
                "fit" to {
                    tap("Half from the coat")
                    for (way in listOf(Offset(0f, -160f), Offset(-22f, 24f), Offset(3f, -40f))) {
                        drag(lying("Half from the coat").center, way)
                    }
                    tap("Use this piece")
                },
                "fit" to {
                    // The letter is folded where the finger touches it, above the first crease and below the last one.
                    touch(listOf(seen("Letter").run { Offset(center.x, top + height / 8) }))
                    touch(listOf(seen("Letter").run { Offset(center.x, bottom - height / 8) }))
                    tap("Long envelope")
                    tap("Slide it in")
                    tap("Use this envelope")
                },
                "bars" to {
                    tap("Covered, letters: 6")
                    tap("Norton")
                    tap("Use this bar")
                },
            )
    }
}
