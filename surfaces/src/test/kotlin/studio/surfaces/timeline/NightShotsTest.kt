package studio.surfaces.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class NightShotsTest {
    private val frames = ViewFrames()

    @Test
    fun threadsSplitsAndMidnight() {
        for (config in everyScreen()) {
            Shot.capture("night-one", config) { sampleBoard(NightView(NightSamples.split), config.dark) }
            Shot.capture("night-three", config) { sampleBoard(NightView(NightSamples.three), config.dark) }
        }
    }

    @Test
    fun theBracketHalfGrownAndGrown() {
        for (config in everyScreen()) {
            for ((name, elapsed) in listOf("half" to HALF_GROWN, "grown" to SilenceMark.DONE)) {
                Shot.capture("night-mark-$name", config) { sampleBoard(marked(elapsed), config.dark) }
            }
        }
    }

    @Test
    fun theSlipsAndThePile() {
        for (config in everyScreen()) {
            for ((name, words) in listOf("one" to listOf("Ticket"), "two" to listOf("I am", "Cart"))) {
                Shot.capture("night-held-$name", config) { heldBoard(NightSamples.papers, words, config.dark) }
            }
        }
        val dark = ShotConfig.PhoneSmall.copy(dark = true)
        Shot.capture("night-held-stay", dark) { heldBoard(NightSamples.three, listOf("desk", "bill"), dark = true) }
        Shot.capture("night-held-pile", ShotConfig.PhoneSmall) {
            val view = remember { NightView(NightSamples.papers) }
            view.marks.touch(Touched.Knotted(view.thingsWith(listOf("Lamp", "Door"))))
            view.peek.lie(view.marks.holding)
            sampleBoard(view, dark = false)
        }
    }

    /** Two of them did not look at a clock: the word, and pale ink over the minutes they may have meant. */
    @Test
    fun whatIsOnlyAboutRight() {
        val small = ShotConfig.PhoneSmall
        for (config in listOf(small, small.copy(dark = true, fontScale = ShotConfig.ACCESSIBLE_FONT))) {
            Shot.capture("night-about", config) { sampleBoard(NightView(NightSamples.about), config.dark) }
            Shot.capture("night-about-held", config) {
                val view = remember { NightView(NightSamples.about) }
                view.marks.touch(view.plan.rows().first { it is NightRow.Bare })
                view.marks.grown = SilenceMark.DONE
                sampleBoard(view, config.dark)
            }
        }
    }

    /** The register is seven minutes fast. The bracket was there before he took the clock. */
    @Test
    fun theClockBeforeHalfWayAndAfter() {
        val small = ShotConfig.PhoneSmall
        for (config in listOf(small, small.copy(dark = true, fontScale = ShotConfig.ACCESSIBLE_FONT))) {
            Shot.capture("night-turn-before", config) { turnedBoard(START, config.dark) }
            Shot.capture("night-turn-half", config) { turnedBoard(HALF, config.dark) }
            Shot.capture("night-turn-after", config) { turnedBoard(FULL, config.dark) }
        }
    }

    @Composable
    private fun turnedBoard(
        part: Double,
        dark: Boolean,
    ) {
        val view = remember { NightView(NightSamples.clock) }
        val lane = view.plan.lanes.first()
        val quiet = lane.silences.first { it.after.note.dial != null }
        view.marks.open(SilenceMark(lane.lane.id, quiet, quiet.gap.at.minutes + ONE))
        view.marks.grown = SilenceMark.DONE
        view.take(view.night.dials.single())
        view.turns.turn(part)
        view.turns.finger = HANDLE.takeIf { part == HALF }
        if (part != HALF) {
            view.choose(right = part == FULL)
            view.turns.lie()
        }
        sampleBoard(view, dark)
    }

    /** With the things that begin with these [words] in his hand. */
    @Composable
    private fun heldBoard(
        night: Night,
        words: List<String>,
        dark: Boolean,
    ) {
        val view = remember { NightView(night) }
        for (thing in view.thingsWith(words)) if (thing !in view.marks.holding.things) view.marks.take(thing)
        view.peek.lie(view.marks.holding)
        sampleBoard(view, dark)
    }

    private fun NightView.thingsWith(words: List<String>): List<Thing> =
        plan.lanes.flatMap { it.things }.filter { thing -> words.any { thing.note.words.startsWith(it) } }

    /** A bracket as it stands after [elapsed] ms in the longest silence of the first thread. */
    private fun marked(elapsed: Double): NightView {
        val view = NightView(NightSamples.three)
        val lane = view.plan.lanes.first()
        val quiet = lane.silences.maxBy { it.gap.minutes }
        val at = quiet.gap.at.minutes + quiet.gap.minutes / THIRD
        view.marks.open(SilenceMark(lane.lane.id, quiet, at))
        view.marks.grown = elapsed
        return view
    }

    @Test
    fun aPanOfSixtyFramesRecomposesNothingAndLaysOutNoText() {
        val view = NightView(NightSamples.three)
        var desk: NightDesk? = null
        frames.mount { host ->
            host.setContent { sampleBoard(view, dark = true) { desk = it } }
            frames.advance(SETTLE)
            host.drawn()
            frames.advance(SETTLE)
            view.look(checkNotNull(view.axis).step(START, nearer = true))
            host.drawn()
            val words = checkNotNull(desk).words
            val before = words.measured
            val changes = changes()
            repeat(PAN) {
                view.look(checkNotNull(view.axis).pan(STEP))
                frames.advance(FRAME)
                host.drawn()
            }
            assertTrue(before > ONE)
            assertEquals(before, words.measured)
            assertEquals(changes, changes())
        }
    }

    private fun changes(): Long = Recomposer.runningRecomposers.value.sumOf { it.changeCount }

    private fun ComposeView.drawn() {
        (getChildAt(FIRST) as RootForTest).measureAndLayoutForTest()
        val page = ImageBitmap(width, height).asAndroidBitmap()
        draw(android.graphics.Canvas(page))
    }

    private companion object {
        const val SETTLE = 320L
        const val HALF_GROWN = 60.0
        const val THIRD = 3
        const val FRAME = 16L
        const val PAN = 60
        const val STEP = -3.0
        const val START = 0.0
        const val HALF = 0.5
        const val HANDLE = 140f
        const val FIRST = 0
        const val ONE = 1
    }
}

internal fun everyScreen(): List<ShotConfig> =
    listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall).flatMap { phone ->
        listOf(phone, phone.copy(dark = true), phone.copy(dark = true, fontScale = ShotConfig.ACCESSIBLE_FONT))
    }

@Composable
internal fun sampleBoard(
    view: NightView,
    dark: Boolean,
    onDesk: (NightDesk) -> Unit = {},
) {
    StudioTheme(dark = dark, reduceMotion = true) {
        nightPage(view, Modifier.fillMaxSize().background(Studio.colors.surface0), onDesk)
    }
}
