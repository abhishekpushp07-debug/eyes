package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.bench.Bench
import studio.script.model.Words
import studio.script.model.story.LayerKind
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

/** Whoever needs large letters and hears nothing has only the words: on the smallest phone they stand there whole. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LargeLettersTest {
    private val bench = BenchFixture.bench

    @Test
    fun aPieceCutOut() = everywhere(Bench.Form.MOMENT, P62Words.ANSWER) { follow(it).pin() }

    @Test
    fun aSide() = everywhere(Bench.Form.SIDE, P62Words.FROM_RIGHT) { set(Hands(turn = 100)) }

    @Test
    fun anHour() = everywhere(Bench.Form.CLOCK, P62Words.BEGAN) { if (clock == null) lay(knownHours.first()) }

    @Test
    fun aRoom() {
        for ((scale, language) in letters) {
            loudPhone()
            val desks = listOf(office, officeAgain, garage).map { BenchDesk(it.bench, 8_000L) }
            val others = desks.drop(1).toPersistentList()
            val rooms = RoomsDesk(desks.first()).apply { choose(others.last()) }
            small(scale, language, {
                questionFrame("Which one was recorded in the same place?", "bench") {
                    roomsPage(rooms, others, roomsPhone(), ::sentBy) {}
                }
            }) { whole(P62Words.ANSWER, language, "$language at $scale") }
        }
    }

    /** Voice, something plain behind it and something hidden, all at once: only the line that says least may be cut. */
    @Test
    fun whatIsHeardPlainlyIsWholeEvenWhenSomethingIsHiddenBesideIt() {
        for ((scale, language) in letters) {
            loudPhone()
            val desk = BenchDesk(bench).half()
            small(scale, language, {
                questionFrame("Where was a piece cut out?", "bench") {
                    askedBench(desk, BenchFixture.phone(), Bench.Form.MOMENT, SoundTable(emptyList(), emptyList())) {}
                }
            }) {
                val page = bench.page(desk.reel.placeMs, false, desk.hands.mix())
                assertEquals(listOf("said-1", "wheels"), page.plain.map { it.id })
                assertTrue(page.something, "the hum is hidden")
                nodes()
                assertEquals(0, desk.said.value, "$language at $scale: the words begin at the top")
                desk.set(desk.hands.copy(room = 0f))
                nodes()
                assertEquals(page.copy(something = false), bench.page(desk.reel.placeMs, false, desk.hands.mix()))
                assertEquals(0, desk.said.maxValue, "$language at $scale: the same words without the hidden one")
            }
        }
    }

    private fun BenchDesk.follow(ms: Long) = apply { reel.follow(ms) }

    /** Every sound under the line, with the voice up, half down and gone: no line of its words is cut. */
    private fun everywhere(
        form: Bench.Form,
        key: String,
        play: BenchDesk.(Long) -> Unit,
    ) {
        for ((scale, language) in letters) {
            loudPhone()
            val desk = BenchDesk(bench)
            small(scale, language, {
                questionFrame("A question that takes more than a line", "bench") {
                    askedBench(desk, BenchFixture.phone(), form, SoundTable(emptyList(), hours(form))) {}
                }
            }) {
                for (mark in bench.marks) {
                    desk.play(mark.fromMs)
                    for (voice in listOf(100f, 40f, 0f)) {
                        desk.follow(mark.fromMs).set(desk.hands.moved(LayerKind.VOICE, voice))
                        nodes()
                        val seen = "$form, $language at $scale, ${mark.id} with the voice at $voice"
                        assertEquals(0, desk.said.maxValue, seen)
                    }
                }
                desk.follow(BenchFixture.TONE).play(BenchFixture.TONE)
                whole(key, language, "$form, $language at $scale")
                val said = Words.of(language).text(P62Words.SOMETHING)
                desk.set(desk.hands.copy(voice = 100f, turn = desk.hands.turn))
                assertWhole(nodes().single { said in it.description }, "$form, words in $language at $scale")
            }
        }
    }

    private fun hours(form: Bench.Form) = if (form == Bench.Form.CLOCK) knownHours else emptyList()

    private val letters = listOf(1f, 1.5f, 2f).flatMap { scale -> listOf("en", "hi", "hi-Latn").map { scale to it } }

    private fun small(
        scale: Float,
        language: String,
        page: @Composable () -> Unit,
        play: SpokenScreen.() -> Unit,
    ) = spokenScreen({
        CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
            // The first box gets the size of the screen of the tests, whatever it asks for.
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.size(360.dp, 640.dp).clipToBounds()) { benchWords(language) { page() } }
            }
        }
    }, play)

    /** The key begins with what it says in every case: a time or a name comes after it. */
    private fun SpokenScreen.whole(
        key: String,
        language: String,
        seen: String,
    ) {
        val begins = Words.of(language).text(key).substringBefore('{')
        assertWhole(nodes().last { it.clickable && (it.label + it.description).startsWith(begins) }, "$seen, the key")
    }

    private fun assertWhole(
        node: SemanticsNode,
        seen: String,
    ) {
        val there = node.boundsInRoot
        assertEquals(node.size.height.toFloat(), there.height, seen)
        assertTrue(there.top >= 0f && there.bottom <= 640f, "$seen: $there")
    }
}
