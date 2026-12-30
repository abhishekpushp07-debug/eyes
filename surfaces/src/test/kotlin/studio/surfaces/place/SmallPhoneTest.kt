package studio.surfaces.place

import android.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.place.evidence
import studio.render.scene3d.fake.FakeScene3d
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.surfaces.SpokenScreen
import studio.surfaces.StoreRoomPlace
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.tokens.ColorTokens
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a phone of 360 x 640 has left under its clock and over three navigation buttons, with one length laid on another. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SmallPhoneTest {
    private val place = StoreRoomPlace.named
    private val buttons = listOf(LexKeys.CHAT_BACK, LexKeys.DECISION_CONFIRM).map { Words.of("en").text(it) }
    private val question = "Which length shows that the crate never came through the hatch?"
    private val tiers =
        listOf(
            PlaceMeans(model = false, rounds = false),
            PlaceMeans(model = false, rounds = true),
            PlaceMeans(model = true, rounds = true),
        )

    private val scene = FakeScene3d()
    private var offered = NONE

    private class Heights(
        val page: String,
        val picture: Int,
        val back: Int,
        val confirm: Int,
    ) {
        override fun toString() = "$page: picture $picture, Back $back, Confirm $confirm"
    }

    private fun page(
        letters: Float,
        means: PlaceMeans,
        offer: Boolean = false,
        play: SpokenScreen.(OpenPlace) -> Unit,
    ) {
        val open = OpenPlace(place, Ask.TAPE, PlaceSession(place).open(means))
        listOf("d", "hatch-b", "hatch-c").forEach { open.touch(listOf(it)) }
        val crate = checkNotNull(Places.evidence(place, "crate-a", "crate-b"))
        open.shelf = open.shelf.keep(crate).carry(crate)
        val media = PlaceMedia(scene.takeIf { means.model }) { StoreRoomPlace.image(it.value) }
        val deeds = PlaceDeeds({ null }, question, onBack = {}) {}
        RuntimeEnvironment.setFontScale(letters)
        try {
            spokenScreen({
                Box(Modifier.wrapContentSize(Alignment.TopStart).size(WIDE.dp, HIGH.dp)) {
                    InWords { PlaceSheet(open, media, deeds, if (offer) ({ offered++ }) else null) }
                }
            }) { play(open) }
        } finally {
            RuntimeEnvironment.setFontScale(PLAIN)
        }
    }

    private fun SpokenScreen.heights(page: String): Heights {
        fun List<SemanticsNode>.highest() = maxOfOrNull { it.boundsInRoot.height.toInt() } ?: NONE
        val names = place.stands.map { it.label } + place.label
        val (back, confirm) = buttons.map { said -> nodes().filter { it.label == said }.highest() }
        return Heights(page, nodes().filter { !it.clickable && it.description in names }.highest(), back, confirm)
    }

    @Test
    fun theWayOutAndTheAnswerAreWholeAndThePictureCanBeTouched() {
        val seen =
            listOf(PLAIN, LARGE, LARGEST).flatMap { letters ->
                tiers.map { means ->
                    lateinit var found: Heights
                    page(letters, means) { found = heights("$letters ${means.tier()}") }
                    found
                }
            }
        println(seen.joinToString("\n", prefix = "HEIGHTS\n"))
        val small = seen.filter { minOf(it.back, it.confirm) < TARGET || it.picture < WORKABLE }
        assertEquals(emptyList(), small, "$seen")
    }

    /** After three wrong lengths. Nothing has to be folded out or scrolled to first. */
    @Test
    fun theWrittenAnswersAreInSightBesideTheWayOutAndTheAnswer() {
        val offer = Words.of("en").text(LexKeys.DECISION_SHOW_OPTIONS)
        for (means in tiers) {
            page(LARGEST, means, offer = true) {
                val seen = nodes()
                for (said in buttons + offer) {
                    val at = seen.single { it.label == said }.boundsInRoot
                    assertTrue(at.height >= TARGET && at.bottom <= HIGH && at.right <= WIDE, "$said at $at")
                }
                assertTrue(heights("").picture >= WORKABLE)
                pick(offer)
            }
        }
        assertEquals(tiers.size, offered)
    }

    private fun SpokenScreen.top(said: String) = nodes().single { it.label == said }.positionInRoot.y

    private fun SemanticsNode.isRows() = SemanticsActions.ScrollBy in config && positionInRoot.y >= WORKABLE

    /** The rows under the picture, as the phone's own reader moves them. */
    private fun SpokenScreen.rows(): (Float) -> Unit {
        val page = nodes().first { it.isRows() }
        val by = checkNotNull(page.config[SemanticsActions.ScrollBy].action)
        return { far ->
            check(by(STILL, far))
            advance(A_MOMENT)
        }
    }

    /** A real finger. On the picture it turns the room, under it the same finger moves the rows and nothing else. */
    @Test
    fun aFingerOnThePictureTurnsTheRoomAndMovesNoRow() =
        page(LARGEST, tiers.last()) { open ->
            val model = checkNotNull(scene.lastPlace)
            val picture = nodes().filter { !it.clickable && it.description == place.label }.maxBy { it.size.height }
            model.attach(picture.size.width, picture.size.height)
            model.firstFrame()
            val middle = picture.boundsInRoot.center

            fun drags(from: Offset): Pair<Boolean, Boolean> {
                val before = model.sight.value.look to top(FIRST)
                touch(List(STEPS) { from + Offset(STEP * it, -STEP * it) })
                advance(A_MOMENT)
                return (model.sight.value.look != before.first) to (top(FIRST) != before.second)
            }
            val was = open.state
            assertEquals(true to false, drags(middle - Offset(STEP, -STEP) * HALF))
            rows()(-HIGH.toFloat())
            assertEquals(false to true, drags(nodes().single { it.label == FIRST }.boundsInRoot.center))
            assertEquals(was, open.state, "and nothing was touched")
        }

    /** The reader goes on to what is not in sight yet, and by scrolling every button comes whole into sight. */
    @Test
    fun everyButtonComesWholeIntoSightByScrolling() =
        page(LARGEST, tiers.last()) {
            fun told() = nodes().filter { it.clickable }.associateBy { it.label.ifEmpty { it.description } }
            val left = told().keys.toMutableSet()
            assertTrue(left.containsAll(listOf(FIRST, "Plan", "List", "Remove", "Take it off") + buttons), "$left")
            val scroll = rows()
            scroll(-HIGH.toFloat())
            repeat(HIGH / TARGET) {
                left -= told().filterValues { it.boundsInRoot.height.toInt() == it.size.height }.keys
                scroll(TARGET.toFloat())
            }
            assertEquals(emptySet(), left)
        }

    /** What the tape reads is said under the picture. It comes there by itself, wherever the rows stood. */
    @Test
    fun whatHeHasJustReadComesIntoSight() =
        page(LARGEST, tiers.last()) { open ->
            fun seen() = nodes().single { "70 cm" in it.label }.boundsInRoot
            rows()(-HIGH.toFloat())
            val before = seen()
            for (end in listOf("hatch-b", "hatch-c")) {
                open.touch(listOf(end))
                advance(A_MOMENT)
            }
            val foot = nodes().single { it.label == buttons.first() }.boundsInRoot
            assertTrue(seen().height > before.height && seen().bottom <= foot.top, "$before, ${seen()} over $foot")
        }

    /** A line that is cut looks like the last one. Where there is more to come the rows end in bare paper instead. */
    @Test
    fun whereThereIsMoreToComeTheRowsFadeAway() =
        page(LARGEST, tiers.last()) {
            val paper = ColorTokens.Light.surface1.toArgb()
            val scroll = rows()
            scroll(-HIGH.toFloat())
            val edge =
                nodes()
                    .single { it.label == buttons.first() }
                    .boundsInRoot.top
                    .toInt()
                    .dec()
            var looked = NONE
            repeat(HIGH / TARGET) {
                val way = nodes().first { it.isRows() }.config[SemanticsProperties.VerticalScrollAxisRange]
                if (way.value() < way.maxValue()) {
                    val seen = drawn()
                    val ink = (NONE until WIDE).maxOf { far(seen.getPixel(it, edge), paper) }
                    assertTrue(ink <= FAINT, "$ink at ${way.value()} of ${way.maxValue()}")
                    looked++
                }
                scroll(TARGET.toFloat())
            }
            assertTrue(looked >= A_FEW, "only $looked times there was more to come")
        }

    private fun far(
        one: Int,
        other: Int,
    ): Int = listOf<(Int) -> Int>(Color::red, Color::green, Color::blue).maxOf { part -> abs(part(one) - part(other)) }

    private companion object {
        const val NONE = 0
        const val WIDE = 360
        const val HIGH = 568
        const val PLAIN = 1f
        const val LARGE = 1.5f
        const val LARGEST = 2f

        /** What a finger needs, and what the picture needs so that a finger can work in it. */
        const val TARGET = 48
        const val WORKABLE = 180

        /** The letter of the first stand, at the head of the rows. */
        const val FIRST = "A"
        const val STEPS = 5
        const val A_FEW = 3

        /** The last line of the fade is almost bare. */
        const val FAINT = 12
        const val STEP = 20f
        const val HALF = 2f
        const val STILL = 0f
        const val A_MOMENT = 1_000L
    }
}
