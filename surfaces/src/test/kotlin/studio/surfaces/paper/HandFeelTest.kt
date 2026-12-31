package studio.surfaces.paper

import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.story.PaperBox
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Haptics

/** What two notes give back to the finger that touches them, to a hand that is large for them, and to whoever only hears them. */
@Suppress("MagicNumber") // Places on a small screen.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HandFeelTest {
    private val notes = HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot")
    private val desk = notes.desk()
    private val table = HandTable(desk.question)
    private val felt = mutableListOf<HapticSpec>()
    private lateinit var view: View

    /** Without sound the finger is all that tells whether the letter came along. */
    @Test
    fun aLetterThatComesAlongFeelsOtherThanOneThatGoesBack() =
        play {
            tap(alone(EARLIER, "tail", null))
            assertEquals(listOf(Haptics.tick), felt)
            tap(alone(LATER, "dot", "tail"))
            assertEquals("The strip waits for its partner", listOf(Haptics.tick, Haptics.soft), felt)
            assertEquals(1, table.holes(false).size + table.holes(true).size)
        }

    /** Through the hole one sees the table. There is nothing to feel there either. */
    @Test
    fun aHoleIsNotCutOutOnceMore() =
        play {
            val tail = alone(EARLIER, "tail", null)
            repeat(2) { tap(tail) }
            assertEquals(listOf(Haptics.tick), felt)
        }

    /** Nothing that he touches stays without an answer, and the answer goes with the next touch. */
    @Test
    fun aTouchThatDoesNothingSaysSo() =
        play {
            fun said() = LINES.filter { line -> readAloud().any { it.startsWith(line) } }
            val spots = table.spots(false).map { pose(EARLIER).box(it.box).translate(window(EARLIER).topLeft) }
            val bare = window(EARLIER).points().first { point -> spots.all { it.away(point) > FINGER } }
            val tail = alone(EARLIER, "tail", null)
            assertEquals(emptyList<String>(), said())
            tap(bare)
            assertEquals(listOf(LINES.first()), said())
            tap(tail)
            assertEquals(emptyList<String>(), said())
            tap(tail)
            assertEquals(listOf(LINES[1]), said())
            tap(alone(LATER, "dot", "tail"))
            assertEquals(listOf(LINES.last()), said())
            tap(Offset(window(LATER).center.x, window(LATER).bottom + 20f))
            assertEquals(emptyList<String>(), said())
        }

    /** The letters of a hand lie over one another. Where two are under one finger, the one that is waited for is meant. */
    @Test
    fun ofTwoLettersUnderOneFingerTheOneTheStripWaitsForIsCutOut() =
        play {
            val spots = table.spots(true)
            val pose = pose(LATER)
            val (point, waited) =
                window(LATER).points().firstNotNullOf { point ->
                    val at = point - window(LATER).topLeft
                    val plain = pose.nearest(at, spots, FINGER.toFloat(), null)
                    val other =
                        spots.map { it.trait }.distinct().firstOrNull {
                            it != plain?.trait &&
                                pose.nearest(at, spots, FINGER.toFloat(), it)?.trait == it
                        }
                    other?.let { point to it }
                }
            check(table.lift(table.spots(false).first { it.trait == waited }, second = false))
            advance(100)
            tap(point)
            assertEquals(listOf(waited), table.strip.pairs)
        }

    /** With less motion nothing crosses the page: the first frame after the touch is the last one. */
    @Test
    fun aCutFliesOnlyForWhoeverLikesMotion() {
        for (still in listOf(true, false)) {
            val notes = HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot")
            val table = HandTable(notes.desk().question)
            play(still, table) {
                tap(alone(EARLIER, "tail", null))
                val now = picture()
                advance(1_000)
                val moved = now.changes(picture()).count(window(EARLIER)::contains)
                assertEquals("$moved points, still: $still", still, moved == 0)
            }
        }
    }

    /** A paper that slides off its window is lost: nothing on the table brings it back. */
    @Test
    fun aNoteNeverLeavesItsWindowHoweverFarItIsPushed() {
        val whole = PaperBox(0.0, 0.0, 1.0, 1.0)
        val ways = listOf(0.5f, 1.4f, 3f).flatMap { ratio -> listOf(1f, 3f).map { ratio to it } }
        for ((ratio, zoom) in ways) {
            for (push in listOf(Offset(-9_000f, -9_000f), Offset(9_000f, 9_000f))) {
                val pose = SheetPose().apply { lie(Size(100f, 60f), ratio) }
                pose.move(Offset(50f, 30f), push, zoom)
                val box = pose.box(whole)
                assertTrue("$box", box.left <= 0.01f && box.right >= 99.99f)
                val middle = box.center.y - 30f
                val fills = box.top <= 0.01f && box.bottom >= 59.99f
                assertTrue("$box", if (box.height <= 60f) middle in -0.01f..0.01f else fills)
            }
        }
    }

    @Test
    fun whatLiesBetweenTheFingersStaysBetweenThem() {
        val pose = SheetPose().apply { lie(Size(100f, 100f), 1f) }
        val fingers = Offset(80f, 30f)
        for (zoom in listOf(2f, 1.5f, 0.6f)) {
            val before = (fingers - pose.at) / pose.scale
            pose.move(fingers, Offset.Zero, zoom)
            val after = (fingers - pose.at) / pose.scale
            assertTrue("$zoom: $before $after", (before - after).getDistance() < 0.1f)
        }
    }

    /** On a phone of 360 dp the dot of an i is as wide as a pencil line. Made larger, a fingertip meets it alone. */
    @Test
    fun theSmallestLetterCanBeMadeAsLargeAsAFingertip() {
        val pose =
            SheetPose().apply {
                lie(
                    Size(336f, 200f),
                    HandNotes.picture("note-a").run { width.toFloat() / height },
                )
            }
        repeat(20) { pose.move(Offset.Zero, Offset.Zero, 2f) }
        val smallest = table.spots(false).map { pose.box(it.box) }.minOf { maxOf(it.width, it.height) }
        assertTrue("$smallest", smallest >= 48f)
    }

    /** Somebody who listens is on one of the papers when this happens at the foot of the table. */
    @Test
    fun theCutThatWaitsAndTooFewPairsAreToldWithoutBeingAskedFor() =
        play {
            act("Tail of the g")
            assertTrue("${live()}", live().any { "Tail of the g and the y, only from one paper so far" in it })
            nodes().single { it.clickable && it.label == "One hand" }.activate()
            assertTrue("${live()}", live().any { "Too little to be sure. It takes" in it })
        }

    /** What a finger does by resting on a pair, a reader does with one word. */
    @Test
    fun aReaderLaysOneCutOverTheOtherAndItLiesDownAgain() =
        play {
            repeat(2) { act("Tail of the g") }
            advance(1_000)
            val before = picture()
            val pair = nodes().single { "On the first paper" in it.description && it.clickable }
            assertEquals("Lay one over the other", pair.config[SemanticsActions.OnClick].label)
            pair.activate()
            advance(400)
            assertTrue(before.changes(picture()).size > 5_000)
            advance(2_000)
            assertEquals(0, before.changes(picture()).size)
        }

    private fun play(
        still: Boolean = true,
        on: HandTable = table,
        game: SpokenScreen.() -> Unit,
    ) = spokenScreen(
        {
            view = LocalView.current
            StudioTheme(dark = false, reduceMotion = still) {
                CompositionLocalProvider(
                    LocalStudioLexicon provides Words.of("en"),
                    LocalHapticPlayer provides { felt += it },
                ) { desk.handSurface(on) }
            }
        },
        game,
    )

    /** What is told by itself, wherever the reader is. */
    private fun SpokenScreen.live(): List<String> =
        nodes()
            .filter { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }
            .map { "${it.label} ${it.description}" }

    private fun SpokenScreen.act(trait: String) =
        check(
            nodes()
                .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
                .first { trait in it.label }
                .action(),
        )

    private fun SpokenScreen.tap(point: Offset) {
        PaperHand(view).run {
            down(listOf(point))
            up()
        }
        advance(48)
    }

    /** The middle of a letter of this [trait], where the finger can mean no other. */
    private fun SpokenScreen.alone(
        note: String,
        trait: String,
        awaited: String?,
    ): Offset {
        val pose = pose(note)
        val window = window(note)
        val spots = table.spots(note == LATER)
        return spots.filter { it.trait == trait }.firstNotNullOf { spot ->
            val at = pose.box(spot.box).center
            (at + window.topLeft).takeIf {
                window.deflate(FINGER.toFloat()).contains(it) &&
                    pose.nearest(at, spots, FINGER.toFloat(), awaited) === spot
            }
        }
    }

    private fun SpokenScreen.window(note: String): Rect = nodes().first { it.description == note }.boundsInRoot

    private fun SpokenScreen.pose(note: String): SheetPose {
        val page = HandNotes.picture(if (note == EARLIER) "note-a" else "note-c")
        return SheetPose().apply { lie(window(note).size, page.width.toFloat() / page.height) }
    }

    private fun Rect.points(): List<Offset> =
        (top.toInt() + 30..bottom.toInt() - 30 step 3).flatMap { y ->
            (left.toInt() + 30..right.toInt() - 30 step 3).map { Offset(it.toFloat(), y.toFloat()) }
        }

    private companion object {
        const val EARLIER = "Note from March"
        const val LATER = "Note from May"

        /** For bare paper, for a hole, and for a letter that the strip does not wait for. */
        val LINES =
            listOf(
                "Nothing to lift out here",
                "This is lifted out already",
                "First the same one from this paper: Tail of the g",
            )
    }
}
