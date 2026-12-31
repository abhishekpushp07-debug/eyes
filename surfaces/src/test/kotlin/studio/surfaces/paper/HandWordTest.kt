package studio.surfaces.paper

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.paper.Papers
import studio.script.model.Words
import studio.script.model.story.PaperBox
import studio.surfaces.SpokenScreen
import studio.surfaces.description
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import java.io.File

/** Whether the pen was lifted between two letters is seen on a word. The words are those that the title itself has marked. */
@Suppress("MagicNumber") // Points of a small screen.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HandWordTest {
    private val notes = HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot").use { it.desk() }
    private val question =
        notes.question.run { Papers.Question("hand", held.marked("note-a"), listOf(others.single().marked("note-c"))) }
    private val table = HandTable(question)

    /** Whoever wonders about a plain word touches it, and there he has it. On a letter he still gets the letter. */
    @Test
    fun aPlainWordOnMostLinesIsCutOutByOneTouch() {
        for (second in listOf(false, true)) {
            val page = HandNotes.picture(if (second) "note-c" else "note-a")
            val pose = SheetPose().apply { lie(Size(336f, 200f), page.width.toFloat() / page.height) }
            val spots = table.spots(second)
            val (words, letters) = spots.partition { it.trait == JOINS }
            val lines = words.map { (it.box.y * LINES).toInt() }.toSet()
            assertTrue("Words on the lines $lines", lines.size >= 4)
            for (spot in words + letters) {
                val met = pose.nearest(pose.box(spot.box).center, spots, FINGER.toFloat(), null)
                assertEquals("${spot.trait} ${spot.index}", spot.trait == JOINS, met?.trait == JOINS)
            }
        }
    }

    /** A word is wider than a letter. On the strip it takes no more room than its cards need to be seen and taken off. */
    @Test
    fun aWordOnTheStripLeavesTheOthersAndEveryCrossInSight() {
        for (trait in listOf("tail", JOINS)) {
            for (second in listOf(
                false,
                true,
            )) {
                check(table.lift(table.spots(second).first { it.trait == trait }, second))
            }
        }
        on(336) {
            val edge = seen("Note from March").right
            for (name in listOf("Joins between the letters", "Tail of the g and the y")) {
                val cross = seen("Take off $name")
                assertTrue("$name: $cross", cross.width >= 44f && cross.right <= edge)
            }
        }
    }

    private fun on(
        wide: Int,
        game: SpokenScreen.() -> Unit,
    ) = spokenScreen({
        CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
            Box(Modifier.requiredWidth((wide + 2 * AROUND).dp)) {
                PaperDesk(notes.prompt, "word", question, notes.image, { _, _ -> null }, {}).handSurface(table)
            }
        }
    }, game)

    private fun SpokenScreen.seen(words: String): Rect = nodes().single { it.description == words }.boundsInRoot

    /** The sheet with every trait that the title gives it, and not only those of its letters. */
    private fun Papers.Sheet.marked(note: String): Papers.Sheet {
        val block =
            File("../titles/_fixtures/p59/seasons/s1/e1.bind.toml")
                .readText()
                .split("[[papers.$note.features]]")
                .map { it.substringBefore("[papers.") }
                .single { "id = \"$JOINS\"" in it }
        val places =
            PLACE.findAll(block).map { found ->
                val (x, y, width, height) = found.groupValues.drop(1).map(String::toDouble)
                PaperBox(x, y, width, height)
            }
        val joins = Papers.Trait(JOINS, "Joins between the letters", "A look", places.toList().toPersistentList())
        return Papers.Sheet(file, source, size, traits + joins)
    }

    private companion object {
        const val JOINS = "joins"
        const val LINES = 6.5
        const val AROUND = 12
        val PLACE = Regex("\\{ x = ([\\d.]+), y = ([\\d.]+), width = ([\\d.]+), height = ([\\d.]+) }")
    }
}
