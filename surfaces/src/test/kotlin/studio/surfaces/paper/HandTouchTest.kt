package studio.surfaces.paper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.story.PaperBox
import studio.surfaces.SpokenScreen
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.phone.paper.Cut

/** What fingers do on two notes. One point is one pixel here. */
@Suppress("MagicNumber") // Places on a small screen.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HandTouchTest {
    private val notes = HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot")
    private val desk = notes.desk()
    private val table = HandTable(desk.question)
    private lateinit var view: View

    @Test
    fun aTapFindsTheNearestPlaceWithinAFingersReach() =
        play {
            val spots = seen(EARLIER)
            val near = window(EARLIER).points().first { spots.near(it).first in 14f..22f }
            tap(window(EARLIER).points().first { spots.near(it).first in 27f..40f })
            assertNull(table.strip.open)
            tap(near)
            assertEquals(Cut(spots.near(near).second, false), table.strip.open)
        }

    /** What the strip waits for counts only where two places lie under the same finger. */
    @Test
    fun ofTwoPlacesInReachTheNearerOneIsMeant() {
        val pose = SheetPose().apply { lie(Size(100f, 100f), 1f) }
        val left = Spot("left", 0, PaperBox(0.0, 0.0, 0.2, 0.1))
        val right = Spot("right", 0, PaperBox(0.4, 0.0, 0.2, 0.1))
        val over = Spot("over", 0, PaperBox(0.1, 0.0, 0.2, 0.1))
        for (spots in listOf(listOf(left, right), listOf(right, left))) {
            assertEquals("left", pose.nearest(Offset(25f, 5f), spots, 24f, "right")?.trait)
            assertEquals("right", pose.nearest(Offset(35f, 5f), spots, 24f, "left")?.trait)
        }
        for (spots in listOf(listOf(left, over), listOf(over, left))) {
            assertEquals("over", pose.nearest(Offset(12f, 5f), spots, 24f, "over")?.trait)
            assertEquals("left", pose.nearest(Offset(12f, 5f), spots, 24f, null)?.trait)
        }
    }

    @Test
    fun aTapOnNothingLeavesARingThatFadesAndCostsNothing() =
        play {
            val nothing = window(EARLIER).points().first { seen(EARLIER).near(it).first in 40f..90f }
            val before = picture()
            tap(nothing)
            val slip = nodes().single { it.label == NOTHING_HERE }.boundsInRoot
            val ring = before.changes(picture()).filterNot(slip::contains)
            assertTrue("No ring", ring.isNotEmpty())
            assertTrue("$nothing", ring.all { (it - nothing).getDistance() < FINGER + 4 })
            advance(1_000)
            assertEquals("The word stays", emptyList<Offset>(), before.changes(picture()).filterNot(slip::contains))
            assertEquals(0, notes.tried)
        }

    @Test
    fun eachNoteIsMadeLargerOnItsOwn() =
        play {
            val (first, second) = listOf(window(EARLIER), window(LATER))
            val before = picture()
            enlarge(first.center)
            val changed = before.changes(picture())
            assertTrue("${changed.size}", changed.count(first::contains) > 1_000)
            assertEquals(0, changed.count(second::contains))
        }

    /** Two hands on the glass: each paper follows its own. */
    @Test
    fun oneFingerOnEachNoteMovesBoth() =
        play {
            val notes = listOf(window(EARLIER), window(LATER))
            for (note in notes) enlarge(note.center)
            val before = picture()
            PaperHand(view).run {
                down(notes.map { it.center })
                move(notes.map { it.center - Offset(0f, 60f) })
                up()
            }
            advance(100)
            val changed = before.changes(picture())
            for (note in notes) assertTrue("${changed.size}", changed.count(note::contains) > 1_000)
        }

    /** A phone reads a picture while the page is already there, and the picture has a shape of its own. */
    @Test
    fun aLetterIsFoundWhereItIsSeenWhenThePictureComesLate() {
        var there by mutableStateOf(false)
        val late =
            PaperDesk(desk.prompt, desk.key, desk.question, { name ->
                HandNotes.picture(name).takeIf { there }
            }, { _, _ -> null }, desk.submit)
        play(on = late) {
            advance(100)
            there = true
            advance(100)
            val (_, letter) =
                seen(EARLIER).last { (trait, box) ->
                    trait == "tail" &&
                        window(EARLIER).contains(box.center)
                }
            tap(letter.center)
            val box = table.holes(false).single()
            val page = HandNotes.picture("note-a")
            val pose = SheetPose().apply { lie(window(EARLIER).size, page.width.toFloat() / page.height) }
            assertTrue(letter.contains(pose.box(box).translate(window(EARLIER).topLeft).center))
        }
    }

    @Test
    fun fromAWidthOf480TheNotesLieSideBySide() {
        for ((wide, beside) in listOf(479 to false, 480 to true)) {
            play((wide + AROUND).dp) {
                val (first, second) = listOf(EARLIER, LATER).map { name -> place(name) }
                assertEquals("$wide: $first $second", beside, first.y == second.y)
                assertEquals("$wide: $first $second", !beside, first.x == second.x)
            }
        }
    }

    /** Pairs in their order, the cut that waits, and which of many like letters each one is. */
    @Suppress("UNCHECKED_CAST") // A saver hides what it writes.
    @Test
    fun theStripAndItsHolesAreTheSameWhenTheAppComesBack() {
        fun lift(
            trait: String,
            second: Boolean,
            which: Int,
        ) = check(table.lift(table.spots(second).filter { it.trait == trait }[which], second))
        lift("tail", second = false, which = 2)
        lift("tail", second = true, which = 1)
        lift("dot", second = true, which = 1)
        lift("dot", second = false, which = 0)
        lift("lean", second = true, which = 1)
        val saver = HandTable.saver(desk.question) as Saver<HandTable, Any>
        val back = checkNotNull(saver.restore(checkNotNull(with(saver) { SaverScope { true }.save(table) })))
        assertEquals(table.strip.pairs, back.strip.pairs)
        assertEquals(table.strip.open, back.strip.open)
        for (second in listOf(false, true)) assertEquals(table.holes(second), back.holes(second))
        assertEquals(table.proof(), back.proof())
    }

    private fun play(
        width: Dp = Dp.Unspecified,
        on: PaperDesk = desk,
        game: SpokenScreen.() -> Unit,
    ) = spokenScreen(
        {
            view = LocalView.current
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                Box(
                    if (width ==
                        Dp.Unspecified
                    ) {
                        Modifier
                    } else {
                        Modifier.requiredWidth(width)
                    },
                ) { on.handSurface(table) }
            }
        },
        game,
    )

    private fun SpokenScreen.tap(point: Offset) {
        PaperHand(view).run {
            down(listOf(point))
            up()
        }
        advance(48)
    }

    private fun SpokenScreen.enlarge(middle: Offset) {
        PaperHand(view).run {
            down(listOf(middle - Offset(30f, 0f), middle + Offset(30f, 0f)))
            move(listOf(middle - Offset(120f, 0f), middle + Offset(120f, 0f)))
            up()
        }
        advance(100)
    }

    private fun SpokenScreen.note(name: String) = nodes().first { it.description == name }

    private fun SpokenScreen.window(name: String): Rect = note(name).boundsInRoot

    private fun SpokenScreen.place(name: String): Offset = note(name).positionInRoot

    /** The places of a note as they lie on the screen. */
    private fun SpokenScreen.seen(name: String): List<Pair<String, Rect>> {
        val window = window(name)
        val page = HandNotes.picture(if (name == EARLIER) "note-a" else "note-c")
        val pose = SheetPose().apply { lie(window.size, page.width.toFloat() / page.height) }
        return table.spots(name == LATER).map { it.trait to pose.box(it.box).translate(window.topLeft) }
    }

    /** How far away the nearest place is, and its trait. */
    private fun List<Pair<String, Rect>>.near(point: Offset): Pair<Float, String> =
        map { (trait, box) ->
            val edge = Offset(point.x.coerceIn(box.left, box.right), point.y.coerceIn(box.top, box.bottom))
            (point - edge).getDistance() to trait
        }.minBy { it.first }

    /** Points of the window that leave room for a ring. */
    private fun Rect.points(): List<Offset> =
        (top.toInt() + 30..bottom.toInt() - 30 step 3).flatMap { y ->
            (left.toInt() + 30..right.toInt() - 30 step 3).map { Offset(it.toFloat(), y.toFloat()) }
        }

    private fun picture(): Bitmap =
        Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }

    private companion object {
        const val EARLIER = "Note from March"
        const val LATER = "Note from May"
        const val NOTHING_HERE = "Nothing to lift out here"

        /** The table's own edge on both sides. */
        const val AROUND = 24
    }
}
