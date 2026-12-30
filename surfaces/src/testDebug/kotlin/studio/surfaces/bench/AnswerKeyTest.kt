package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties.HorizontalScrollAxisRange
import androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.bench.Bench
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.story.SoundClock
import studio.script.model.story.SoundSide
import studio.script.model.story.SoundTable
import studio.script.model.words.P62Words
import studio.surfaces.SpokenScreen
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.phone.shell.questionFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Whoever knows the answer must be able to give it: on the lowest phone, in the largest letters, while a line says why
 * nothing is heard. A real finger presses the key. It may pull into sight what lies beyond an edge, and that is all.
 */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AnswerKeyTest {
    private val bench = BenchFixture.bench
    private val said = mutableListOf<Target>()

    @Test
    fun aPieceCutOut() =
        asked(Bench.Form.MOMENT, P62Words.ANSWER, Bench.moment(bench.note, BenchFixture.TONE)) { pin() }

    @Test
    fun theLeftSide() =
        asked(Bench.Form.SIDE, P62Words.FROM_LEFT, Bench.side(bench.note, SoundSide.LEFT)) { set(Hands(turn = -100)) }

    @Test
    fun theRightSide() =
        asked(Bench.Form.SIDE, P62Words.FROM_RIGHT, Bench.side(bench.note, SoundSide.RIGHT)) { set(Hands(turn = 100)) }

    @Test
    fun anHour() =
        knownHours.first().let { hour ->
            asked(Bench.Form.CLOCK, P62Words.ANSWER, SoundClock(hour, BenchFixture.TONE).answer) { lay(hour) }
        }

    /** The name of the other room is half of this answer, and the last of them lies far beyond the edge. */
    @Test
    fun aRoom() =
        everywhere { seen, language, letters, gone ->
            val desks = listOf(office, officeAgain, garage).map { BenchDesk(it.bench) }
            val desk = RoomsDesk(desks.first())
            val phone =
                roomsPhone { _, _, _, _ ->
                    QuietTurns().also {
                        it.mute.value = !gone
                        it.broken.value = gone
                    }
                }
            val others = desks.drop(1).toPersistentList()
            low(letters, language, { roomsPage(desk, others, phone, ::longName, said::add) }) {
                tap(LONG, seen)
                assertEquals(garage.bench.note, desk.other(others)?.bench?.note, "$seen: the last name")
                tap(Words.of(language).text(P62Words.ANSWER).substringBefore('{'), seen)
                assertEquals(listOf<Target>(Target.File(garage.bench.note)), said, seen)
                repeat(4) { drag(Offset(180f, 100f), Offset(0f, 150f)) }
                val rooms = nodes().filter { SemanticsActions.SetProgress in it.config }
                val pictures = rooms.map { it.boundsInRoot.height }
                assertTrue(pictures.size == 2 && pictures.all { it >= 40f }, "$seen: the pictures are $pictures high")
            }
        }

    /** The same for the three forms that lie on one bench. */
    private fun asked(
        form: Bench.Form,
        key: String,
        answer: Target,
        play: BenchDesk.() -> Unit,
    ) = everywhere { seen, language, letters, gone ->
        val desk = BenchDesk(bench, BenchFixture.TONE).apply(play)
        val sounds =
            BenchSounds { _, at ->
                QuietAudio(at).also {
                    it.mute.value = !gone
                    if (gone) it.run.value = BenchRun.BROKEN
                }
            }
        val table = SoundTable(emptyList(), knownHours)
        low(letters, language, { askedBench(desk, BenchFixture.phone(sounds), form, table, said::add) }) {
            tap(Words.of(language).text(key).substringBefore('{'), seen)
            assertEquals(listOf(answer), said, seen)
            val strip = nodes().single { it.description == Words.of(language).text(P62Words.PLACE) }.boundsInRoot
            assertTrue(strip.height >= 40f, "$seen: the strip is $strip")
        }
    }

    /** Mute for now, or gone for good: each has a line of its own, and the longer one takes a key away with it. */
    private fun everywhere(play: (seen: String, language: String, letters: Float, gone: Boolean) -> Unit) {
        val phones = listOf(1f, 1.5f, 2f).flatMap { letters -> listOf("en", "hi", "hi-Latn").map { it to letters } }
        for ((language, letters) in phones) {
            for (gone in listOf(false, true)) {
                loudPhone()
                said.clear()
                val seen = "$language at $letters, ${if (gone) "gone" else "mute"}"
                play(seen, language, letters, gone)
            }
        }
    }

    private fun low(
        letters: Float,
        language: String,
        page: @Composable () -> Unit,
        play: SpokenScreen.() -> Unit,
    ) = spokenScreen({
        CompositionLocalProvider(LocalDensity provides Density(1f, letters)) {
            // The first box gets the size of the screen of the tests, whatever it asks for.
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.size(360.dp, LOW.dp).clipToBounds()) {
                    benchWords(language) { questionFrame("A question that takes more than a line", "bench", page) }
                }
            }
        }
    }, play)

    /** A finger on the middle of what can be seen of the last key that begins with [name]. */
    private fun SpokenScreen.tap(
        name: String,
        seen: String,
    ) {
        fun key() = nodes().lastOrNull { it.clickable && (it.label + it.description).startsWith(name) }
        for (pull in 0 until PULLS) {
            val key = checkNotNull(key()) { "$seen: no key begins with $name" }
            if (key.whole() || !pull(key)) break
        }
        val key = checkNotNull(key()) { "$seen: the key that begins with $name went away" }
        val there = key.boundsInRoot
        assertTrue(key.whole(), "$seen: ${key.label} is ${key.size} and only $there of it can be seen")
        advance(500)
        touch(listOf(there.center))
    }

    /** As high as it is laid out, and a thumb finds it. A long name may run out at the side. */
    private fun SemanticsNode.whole() =
        boundsInRoot.let { it.width >= 48f && it.height >= 48f && it.height == size.height.toFloat() }

    /** So far up or along the row that the key comes into sight, and not further. False when nothing goes on there. */
    private fun SpokenScreen.pull(key: SemanticsNode): Boolean {
        fun more(axis: SemanticsPropertyKey<ScrollAxisRange>) =
            nodes()
                .lastOrNull { node -> node.config.getOrNull(axis)?.let { it.value() < it.maxValue() } == true }
                ?.boundsInRoot
        val low = more(VerticalScrollAxisRange)
        val up = if (low == null) 0f else key.positionInRoot.y + key.size.height - low.bottom
        val row = more(HorizontalScrollAxisRange)
        val along = if (row == null) 0f else key.positionInRoot.x + 48f - row.right
        if (low != null && up > 0f) {
            drag(Offset(low.center.x, low.bottom - 8f), Offset(0f, -minOf(up + SLOP, low.height - 16f)))
        } else if (row != null && along > 0f) {
            drag(Offset(row.right - 20f, row.center.y), Offset(-minOf(along + SLOP, row.width - 40f), 0f))
        } else {
            return false
        }
        return true
    }

    /** It rests before it is lifted, so that nothing runs on. */
    private fun SpokenScreen.drag(
        from: Offset,
        way: Offset,
    ) = touch(List(16) { from + way * minOf(it / 8f, 1f) })

    private fun longName(note: AssetId) = sentBy(note).copy(name = LONG)

    private companion object {
        /** What is left of 640 dp between the bars of a phone. */
        const val LOW = 568
        const val PULLS = 12

        /** What a finger moves before anything goes with it, and a little more. */
        const val SLOP = 24f
        const val LONG = "The neighbour on the third floor"
    }
}
