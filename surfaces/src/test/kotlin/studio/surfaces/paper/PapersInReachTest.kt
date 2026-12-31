package studio.surfaces.paper

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.paper.Papers
import studio.script.model.Words
import studio.script.model.story.TypeHabits
import studio.surfaces.SpokenScreen
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.phone.paper.LampState
import java.io.File
import kotlin.test.assertEquals

/** Every paper table as it stands before the answer, where it is fullest: on the smallest phone each word and button is whole. */
@Suppress("MagicNumber") // The smallest phone and what a letter weighs.
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PapersInReachTest(
    private val table: String,
) {
    @Test
    fun everythingCanBeReadAndTouchedAtEverySizeOfLetters() {
        val cut = mutableListOf<String>()
        for (tag in listOf("en", "hi", "hi-Latn")) {
            for (letters in listOf(PLAIN, LARGE, LARGEST)) {
                small(tag, letters) {
                    val at = "$tag $letters"
                    val papers = nodes().filter { !it.clickable && it.label.isBlank() && it.description.isNotBlank() }
                    println("REACH $table $at " + papers.map { "${it.description.take(12)} ${it.sight().size}" })
                    save(drawn(), at)
                    cut += nodes().filterNot { it.whole() }.map { "$at: ${it.said()} ${it.sight()} of ${it.size}" }
                    cut += nodes().flatMap { it.broken() }.map { "$at: a word is broken: $it" }
                }
            }
        }
        assertEquals("", cut.joinToString("\n"))
    }

    private fun small(
        tag: String,
        letters: Float,
        look: SpokenScreen.() -> Unit,
    ) {
        RuntimeEnvironment.setFontScale(letters)
        try {
            spokenScreen({
                CompositionLocalProvider(LocalStudioLexicon provides Words.of(tag)) {
                    Box(
                        Modifier.wrapContentSize(Alignment.TopStart).size(WIDE.dp, HIGH.dp),
                    ) { tables.getValue(table)() }
                }
            }, look)
        } finally {
            RuntimeEnvironment.setFontScale(PLAIN)
        }
    }

    /** All of it is on the screen, or a finger can bring the rest. What has neither a word nor a touch is nobody's loss. */
    private fun SemanticsNode.whole(): Boolean {
        if (said().isBlank() || scrolled()) return true
        val seen = sight()
        val least = if (clickable) TOUCH else NONE
        return seen.width >= maxOf(size.width - ROUNDED, least) && seen.height >= maxOf(size.height - ROUNDED, least)
    }

    /** What a reader sees of a word that found no room: its end on the next line, or dots. */
    private fun SemanticsNode.broken(): List<String> {
        val found = mutableListOf<TextLayoutResult>()
        val _ = config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(found)
        return found.flatMap { laid ->
            val text = laid.layoutInput.text.text
            val ends = (0 until laid.lineCount - 1).map { laid.getLineEnd(it) }
            val dots = listOfNotNull("$text…".takeIf { laid.isLineEllipsized(laid.lineCount - 1) })
            dots + ends.filter { text[it - 1].isLetter() && text[it].isLetter() }.map { text.replaceRange(it, it, "|") }
        }
    }

    private fun save(
        picture: Bitmap,
        at: String,
    ) = File("build/reach").also(File::mkdirs).resolve("$table $at.png").outputStream().use {
        Bitmap.createBitmap(picture, 0, 0, WIDE, HIGH).compress(Bitmap.CompressFormat.PNG, 100, it)
    }

    private fun SemanticsNode.scrolled(): Boolean =
        generateSequence(parent) { it.parent }.any { SemanticsActions.ScrollBy in it.config }

    private fun SemanticsNode.sight() =
        boundsInRoot.intersect(Rect(Offset.Zero, Offset(WIDE.toFloat(), HIGH.toFloat())))

    private fun SemanticsNode.said(): String = label.ifBlank { description }

    internal companion object {
        /** What a phone of 360 x 640 has left under its clock and over three navigation buttons. */
        private const val WIDE = 360
        private const val HIGH = 568
        private const val PLAIN = 1f
        private const val LARGE = 1.5f
        private const val LARGEST = 2f
        private const val TOUCH = 48f
        private const val NONE = 0f
        private const val ROUNDED = 1f

        /** As long as the longest question of the practice title. */
        private const val LONG = "Did one person write the note on the counter and the note without a name?"

        private fun asked(question: Papers.Question) = PaperSample.desk(question, prompt = LONG)

        private val kept = listOf(TypeHabits.MARGIN, TypeHabits.LEADING, TypeHabits.SINKS)

        private val tables: Map<String, @Composable () -> Unit> =
            mapOf(
                "light" to { asked(PaperSample.pressed).lightSurface(LampState(LEFT), "number") },
                "layers" to { asked(PaperSample.lit).layerSurface(BRIGHT, "line") },
                "machine" to { asked(PaperSample.machines).machineSurface(kept) },
                "bars" to { asked(PaperSample.covered).barSurface(BarChoice(bar = "bar-1", word = "weatherby")) },
                "copies" to { asked(PaperSample.copies).barSurface(BarChoice(1, "bar-2")) },
                "torn" to {
                    val mine = checkNotNull(PaperSample.torn.held.torn)
                    asked(PaperSample.torn).tornSurface(mine, TornOpening("near", TornPose.CLOSED))
                },
                "folded" to {
                    val folds = checkNotNull(PaperSample.folded.held.folds)
                    val packet =
                        FoldPose(
                            folds.across.indices
                                .map { Crease(true, it) }
                                .toSet(),
                        )
                    asked(PaperSample.folded).foldSurface(folds, FoldOpening("small", packet, pushed = true))
                },
                "hand" to {
                    val notes = remember { HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot").desk() }
                    asked(notes.question).handSurface(remember { HandTable(notes.question).also { it.full() } })
                },
            )
        private val LEFT = Offset(-1f, 0f)
        private const val BRIGHT = 100

        private fun HandTable.full() {
            for (trait in listOf("tail", "cross-stroke")) {
                for (second in listOf(false, true)) lift(spots(second).first { it.trait == trait }, second)
            }
        }

        @JvmStatic
        @Parameters(name = "{0}")
        fun tables(): List<String> = tables.keys.toList()
    }
}
