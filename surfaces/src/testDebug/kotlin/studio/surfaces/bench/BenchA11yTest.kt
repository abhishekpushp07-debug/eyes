package studio.surfaces.bench

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.bench.Bench
import studio.kernel.Lexicon
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundClock
import studio.script.model.story.SoundTable
import studio.script.model.words.P62Words
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The bench by the reader's own actions, without a finger and without a look at the screen. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BenchA11yTest {
    private val note = BenchFixture.bench.note
    private val said = mutableListOf<Target>()

    @Test
    fun aPieceCutOutIsFoundByTheReaderAlone() =
        inThreeLanguages(Bench.Form.MOMENT) { words ->
            press(words.text(P62Words.PLAY))
            press(words.text(P62Words.PAUSE))
            slide(words.text(P62Words.of(LayerKind.VOICE)), 0f)
            nextUntil(words, "The hum breaks off")
            press(words.text(P62Words.MARK))
            tried(words, P62Words.ANSWER, Bench.moment(note, BenchFixture.CUT))
        }

    @Test
    fun aSideIsFoundByTheReaderAlone() =
        inThreeLanguages(Bench.Form.SIDE) { words ->
            slide(words.text(P62Words.TURN), 100f)
            nextUntil(words, words.text(P62Words.RIGHT))
            tried(words, P62Words.FROM_RIGHT, Target.Hotspot(note, "right"))
        }

    @Test
    fun anHourIsFoundByTheReaderAlone() =
        inThreeLanguages(Bench.Form.CLOCK) { words ->
            slide(words.text(P62Words.of(LayerKind.VOICE)), 0f)
            nextUntil(words, "A long high tone")
            press("Factory siren")
            tried(words, P62Words.ANSWER, SoundClock(knownHours.first(), 8_000L).answer)
        }

    @Test
    fun aRoomIsFoundByTheReaderAlone() {
        for ((language, words) in languages) {
            loudPhone()
            val desks = listOf(office, officeAgain, garage).map { BenchDesk(it.bench, 8_000L) }
            val rooms = RoomsDesk(desks.first())
            val others = desks.drop(1).toPersistentList()
            spokenScreen({
                benchWords(language) {
                    roomsPage(rooms, others, roomsPhone(), ::sentBy) {
                        said += it
                        desks.first().missed(it)
                    }
                }
            }) {
                press(checkNotNull(sentBy(officeAgain.bench.note)).name)
                press(words.text(P62Words.IN_TURN))
                tried(words, P62Words.ANSWER, Target.File(officeAgain.bench.note))
            }
        }
    }

    /** Recording and place, what sounds here, faders, mark. */
    @Test
    fun theReaderGoesFromTheRecordingToTheMark() =
        inThreeLanguages(Bench.Form.MOMENT) { words ->
            val order = nodes().sortedWith(compareBy({ it.turn }, { it.boundsInRoot.top }, { it.boundsInRoot.left }))
            val layers = LayerKind.entries.map { words.text(P62Words.of(it)) }
            val names = listOf(words.text(P62Words.PLACE), words.text(P62Words.SOMETHING)) + layers
            val at = names.map { name -> order.indexOfFirst { it.description.endsWith(name) } }
            val all = at + order.indexOfFirst { it.label == words.text(P62Words.MARK) }
            assertTrue(-1 !in all && all == all.sorted(), "$all")
        }

    /** Words and no key for them: who hears nothing must not have to find out that there are any. */
    @Test
    fun aPhoneThatCannotPlayTheRecordingSaysItInWords() {
        loudPhone()
        val audio = QuietAudio(0L)
        val desk = BenchDesk(BenchFixture.bench, BenchFixture.TONE)
        val phone = BenchFixture.phone({ _, _ -> audio }, wish = false)
        val words = Words.of("en")
        spokenScreen({
            benchWords { askedBench(desk, phone, Bench.Form.MOMENT, SoundTable(emptyList(), emptyList())) {} }
        }) {
            fun here(vararg keys: String) = keys.map { key -> nodes().count { words.text(key) in it.description } }
            assertEquals(listOf(1, 1, 0), here(P62Words.PLAY, P62Words.WRITTEN, P62Words.SOMETHING))
            audio.run.value = BenchRun.BROKEN
            assertEquals(listOf(0, 0, 1), here(P62Words.PLAY, P62Words.WRITTEN, P62Words.SOMETHING))
        }
    }

    private fun inThreeLanguages(
        form: Bench.Form,
        play: SpokenScreen.(Lexicon) -> Unit,
    ) {
        for ((language, words) in languages) {
            loudPhone()
            val desk = BenchDesk(BenchFixture.bench, BenchFixture.TONE)
            val hours = if (form == Bench.Form.CLOCK) knownHours else emptyList()
            spokenScreen({
                benchWords(language) {
                    askedBench(desk, BenchFixture.phone(), form, SoundTable(emptyList(), hours)) {
                        said += it
                        desk.missed(it)
                    }
                }
            }) { play(words) }
        }
    }

    /** The key gives this [answer], and after a miss it says that it was tried and gives it once more. */
    private fun SpokenScreen.tried(
        words: Lexicon,
        key: String,
        answer: Target,
    ) {
        said.clear()
        val name = words.text(key).substringBefore('{')
        val tried = words.text(P62Words.TRIED)
        for (state in listOf(null, tried)) {
            advance(450)
            val here = named(name)
            assertEquals(state, here.config.getOrNull(SemanticsProperties.StateDescription), name)
            here.activate()
        }
        assertEquals(listOf(answer, answer), said)
    }

    private fun SpokenScreen.nextUntil(
        words: Lexicon,
        text: String,
    ) {
        repeat(BenchFixture.bench.marks.size) {
            if (nodes().any { text in it.description }) return
            custom(words.text(P62Words.NEXT_SOUND))
        }
        assertTrue(nodes().any { text in it.description }, text)
    }

    private fun SpokenScreen.slide(
        name: String,
        to: Float,
    ) {
        val fader = nodes().single { it.description == name }
        check(fader.config[SemanticsActions.SetProgress].action?.invoke(to) == true)
    }

    private fun SpokenScreen.press(name: String) = named(name).activate()

    private fun SpokenScreen.named(name: String): SemanticsNode {
        val keys = nodes().filter { it.clickable }
        return checkNotNull(keys.singleOrNull { name in it.description.ifEmpty { it.label } }) {
            "$name among ${keys.map { it.label + it.description }}"
        }
    }

    private val SemanticsNode.turn get() = config.getOrNull(SemanticsProperties.TraversalIndex) ?: 0f

    private val languages = listOf("en", "hi", "hi-Latn").associateWith(Words::of)
}
