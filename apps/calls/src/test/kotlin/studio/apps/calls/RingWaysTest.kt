package studio.apps.calls

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.engine.query.OptionView
import studio.script.model.CallRole
import studio.script.model.Words
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Every way out of a ring: whole on the smallest phone, one step at a time, never through to the page underneath. */
@Suppress("MagicNumber") // How often something happened: not at all, or once.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [Config.NEWEST_SDK])
internal class RingWaysTest {
    private val sent = mutableListOf<RingAct>()
    private val hand = RingHand({}) { act, _ -> sent += act }.apply { offer(CallSample.offer) }
    private val ringing = Ring(CallSample.ravi, video = false, CallSample.offer, CallSample.halfGone)

    /** Whoever needs the largest words is often the one who has no clock, and then there is one way more. */
    @Test
    fun everyWayOutIsWholeOnTheSmallestPhone() {
        val before = RuntimeEnvironment.getFontScale()
        val cut = mutableListOf<String>()
        val asked = listOf("en", "hi", "hi-Latn").flatMap { tongue -> rings.map { it to tongue } }
        try {
            for (letters in listOf(USUAL, LARGE, LARGEST)) {
                RuntimeEnvironment.setFontScale(letters)
                cut += asked.flatMap { (ring, tongue) -> cut(ring, tongue) }.map { "$letters $it" }
            }
        } finally {
            RuntimeEnvironment.setFontScale(before)
        }
        assertEquals("", cut.joinToString("\n"))
    }

    private val rings =
        (listOf(CallSample.ravi, CallSample.longName, CallSample.stranger) + CallSample.twice).flatMap { caller ->
            listOf(CallSample.halfGone, CallTime(waits = CallSample.halfGone.runs)).map {
                ringing.copy(caller = caller, time = it)
            }
        }

    /** Whatever he cannot read whole, or not hit with a thumb. */
    private fun cut(
        ring: Ring,
        tongue: String,
    ): List<String> {
        val words = Words.of(tongue)
        val last = P64Words.CLOCK_PASS.takeIf { ring.time.waits != null }
        val keys = listOfNotNull(P64Words.ANSWER, P64Words.DECLINE, P64Words.MESSAGE, last).map { words.text(it) }
        val cut = mutableListOf<String>()
        onPhone({ Box { Box(Modifier.size(WIDTH.dp, HEIGHT.dp)) { sampleCall(ring, hand, tongue = tongue) } } }) {
            for (word in listOf(ring.caller.contact.name, words.text(P64Words.VOICE)) + keys) {
                val node = nodes().single { it.words == word }
                val seen = node.boundsInRoot
                val thumb = word !in keys || (seen.height >= THUMB && seen.width >= THUMB)
                val whole = node.isWhole(word)
                if (!thumb || seen.bottom > HEIGHT || !whole) cut += "${node.lines(word)} $seen, whole $whole"
            }
        }
        return cut
    }

    private fun SemanticsNode.isWhole(word: String): Boolean {
        val end = checkNotNull(layout).run { getLineBottom(lineCount.dec()) }
        // A line ends in the middle of a pixel.
        return lines(word).joinToString(" ") == word && boundsInRoot.height + PIXEL >= end
    }

    private fun SemanticsNode.lines(word: String): List<String> {
        val text = assertNotNull(layout, word)
        return List(text.lineCount) { word.substring(text.getLineStart(it), text.getLineEnd(it)).trim() }
    }

    /** They are twice as long as our longest answer at all. They roll, and the head of the sheet keeps its place. */
    @Test
    fun everyLineHeCanSendIsWholeOnTheSmallestPhone() {
        val before = RuntimeEnvironment.getFontScale()
        val lines = List(MANY) { RingAct(CallRole.Message, OptionView(it, "${it.inc()} $LINE", tried = false)) }
        val offer = CallSample.offer.copy(messages = lines)
        val writes = RingHand({}) { act, _ -> sent += act }.apply { offer(offer) }
        RuntimeEnvironment.setFontScale(LARGEST)
        try {
            onPhone({
                Box { Box(Modifier.size(WIDTH.dp, HEIGHT.dp)) { sampleCall(ringing.copy(offer = offer), writes) } }
            }) {
                advance(A_MOMENT)
                push("Message")
                val head = nodes().single { it.words == "Message" }.boundsInRoot
                for (words in lines.mapNotNull { it.option?.label }) {
                    val line = rollTo(words)
                    assertTrue(
                        line.isWhole(words) && line.boundsInRoot.bottom <= HEIGHT,
                        "$words: ${line.boundsInRoot}",
                    )
                    assertEquals(head, nodes().single { it.words == "Message" }.boundsInRoot)
                }
                push(checkNotNull(lines.last().option).label)
            }
        } finally {
            RuntimeEnvironment.setFontScale(before)
        }
        assertEquals(listOf(lines.last()), sent)
    }

    private fun CallPhone.rollTo(words: String): SemanticsNode {
        repeat(MANY * MANY) {
            val line = nodes().single { it.words == words }
            if (line.boundsInRoot.height + PIXEL >= line.size.height) return line
            assertTrue(nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.ScrollBy)?.action }(STILL, THUMB))
            advance(A_MOMENT)
        }
        error("Nobody can read $words")
    }

    /** The lines he could send lie over the ring. Back takes them away first, and the next one makes the ring small. */
    @Test
    fun backClosesTheMessagesBeforeItMakesTheRingSmall() {
        var left = 0
        var back: OnBackPressedDispatcher? = null
        onPhone({
            val owner = LocalOnBackPressedDispatcherOwner.current
            SideEffect { back = owner?.onBackPressedDispatcher }
            sampleCall(ringing, hand) { left++ }
        }) {
            advance(A_MOMENT)
            push("Message")
            assertTrue(nodes().any { it.words == CallSample.BUSY })
            assertNotNull(back).onBackPressed()
            advance(A_MOMENT)
            assertTrue(nodes().none { it.words == CallSample.BUSY })
            assertEquals(0, left)
            assertNotNull(back).onBackPressed()
            advance(A_MOMENT)
            assertEquals(1, left)
            assertEquals(emptyList(), sent)
        }
    }

    /** Underneath lies a chat with buttons of its own. */
    @Test
    fun aTapThatMissesEveryKeyStaysInTheRoom() {
        var through = 0
        var rings by mutableStateOf(false)
        onPhone({
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().clickable { through++ })
                if (rings) sampleCall(ringing, hand)
            }
        }) {
            tap(STEP.toFloat())
            assertEquals(1, through, "Nothing lies over the chat yet")
            rings = true
            advance(A_MOMENT)
            for (y in STEP..ShotConfig.PhoneTall.heightDp step STEP) tap(y.toFloat())
            assertEquals(1, through)
        }
    }

    /** The room goes dark whatever the phone looks like, and keeps what he has asked of his phone. */
    @Test
    fun theDarkRoomKeepsStillForWhoeverAskedForIt() {
        for (still in listOf(false, true)) {
            var inside: Pair<Boolean, Boolean>? = null
            onPhone({
                StudioTheme(dark = false, reduceMotion = still) {
                    lightsDown { inside = Studio.dark to Studio.reduceMotion }
                }
            }) { assertEquals(true to still, inside) }
        }
    }

    private companion object {
        const val A_MOMENT = 640L
        const val WIDTH = 360
        const val HEIGHT = 568
        const val THUMB = 48f
        const val USUAL = 1f
        const val LARGE = 1.5f
        const val LARGEST = 2f
        const val PIXEL = 1
        const val STEP = 45
        const val STILL = 0f
        const val MANY = 6
        const val LINE = "The sheet is safe. Let Tarun tell you the rest. If he will not, ask me again by daylight."
    }
}
