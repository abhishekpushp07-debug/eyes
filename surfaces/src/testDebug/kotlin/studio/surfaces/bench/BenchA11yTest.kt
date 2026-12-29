package studio.surfaces.bench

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
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The bench by the reader's own gestures, from the moment it opens, without a finger and without a look at the screen. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BenchA11yTest {
    private val bench = BenchFixture.bench
    private val note = bench.note
    private val said = mutableListOf<Target>()

    @Test
    fun aPieceCutOutIsFoundByTheReaderAlone() =
        inLanguages(Bench.Form.MOMENT) { words ->
            press(words.text(P62Words.PLAY))
            press(words.text(P62Words.PAUSE))
            voiceDown(words)
            nextUntil(words, "The hum breaks off")
            press(words.text(P62Words.MARK))
            tried(words, P62Words.ANSWER, Bench.moment(note, BenchFixture.CUT))
        }

    /** The break lasts less than half a second. Whoever only swipes along the strip must not pass over it. */
    @Test
    fun aPieceCutOutIsFoundBySwipesAlongTheStrip() =
        inLanguages(Bench.Form.MOMENT) { words ->
            voiceDown(words)
            var swipes = 0
            while (nodes().none { "The hum breaks off" in it.description } && swipes < 25) {
                swipe(words.text(P62Words.PLACE), up = true)
                swipes++
            }
            press(words.text(P62Words.MARK))
            tried(words, P62Words.ANSWER, Bench.moment(note, BenchFixture.CUT))
        }

    @Test
    fun aSideIsFoundByTheReaderAlone() =
        inLanguages(Bench.Form.SIDE) { words ->
            swipe(words.text(P62Words.TURN), up = true, times = 2)
            nextUntil(words, words.text(P62Words.RIGHT))
            tried(words, P62Words.FROM_RIGHT, Target.Hotspot(note, "right"))
        }

    @Test
    fun anHourIsFoundByTheReaderAlone() =
        inLanguages(Bench.Form.CLOCK) { words ->
            voiceDown(words)
            nextUntil(words, "A long high tone")
            press("Factory siren")
            tried(words, P62Words.ANSWER, SoundClock(knownHours.first(), 8_000L).answer)
        }

    /** He hears of each of the others what its room sounds like, and answers with the one that sounds like this one. */
    @Test
    fun aRoomIsFoundByTheReaderAlone() =
        roomsInLanguages { words ->
            fun hums() = nodes().map { it.label }.filter { "hum" in it }
            assertEquals(listOf("A low even hum"), hums())
            press(checkNotNull(sentBy(garage.bench.note)).name)
            assertEquals(2, hums().distinct().size, "another room")
            // Two are from her, and this one is no choice.
            press(checkNotNull(sentBy(officeAgain.bench.note)).name)
            assertEquals(1, hums().distinct().size, "the same room")
            press(words.text(P62Words.IN_TURN))
            tried(words, P62Words.ANSWER, Target.File(officeAgain.bench.note))
        }

    /** Recording and place, what sounds here, faders, and last what answers. */
    @Test
    fun theReaderGoesFromTheRecordingToTheAnswer() {
        for (form in listOf(Bench.Form.MOMENT, Bench.Form.SIDE, Bench.Form.CLOCK)) {
            inLanguages(form, BenchFixture.TONE) { words ->
                val layers = LayerKind.entries.map { words.text(P62Words.of(it)) }
                val tools =
                    when (form) {
                        Bench.Form.SIDE -> layers + words.text(P62Words.TURN) + words.text(P62Words.FROM_RIGHT)
                        Bench.Form.CLOCK -> listOf(slip(words)) + layers + words.text(P62Words.ANSWER)
                        else -> layers + words.text(P62Words.MARK)
                    }
                if (form == Bench.Form.SIDE) swipe(words.text(P62Words.TURN), up = true, times = 2)
                if (form == Bench.Form.CLOCK) press(slip(words))
                inOrder(listOf(words.text(P62Words.PLACE), words.text(P62Words.SOMETHING)) + tools, "$form")
            }
        }
        roomsInLanguages { words ->
            press(checkNotNull(sentBy(garage.bench.note)).name)
            val recordings = listOf("Mira, 1 Jan, 21:14", "Kabir, 2 Jan, 09:14")
            val hums =
                listOf(office, garage).map {
                    it.bench.marks
                        .last()
                        .text
                }
            inOrder(recordings + hums + words.text(P62Words.IN_TURN) + words.text(P62Words.ANSWER), "rooms")
        }
    }

    /** As long as the voice lies over it, neither "next sound" nor a swipe along the whole strip tells what is behind it. */
    @Test
    fun noWayOfTheReaderLeadsBehindTheVoice() {
        val words = Words.of("en")
        val next: SpokenScreen.() -> Unit = { custom(words.text(P62Words.NEXT_SOUND)) }
        val swipe: SpokenScreen.() -> Unit = { swipe(words.text(P62Words.PLACE), up = true) }
        val behind = bench.marks.filter { it.id in listOf("tone", "wheels", "break") }.map { it.text }
        for ((way, steps) in listOf(next to bench.marks.size, swipe to 60)) {
            for (voice in listOf(100, 0)) {
                val told = mutableSetOf<String>()
                inLanguages(Bench.Form.MOMENT, languages = mapOf("en" to words)) {
                    if (voice == 0) voiceDown(words)
                    repeat(steps) {
                        way()
                        val now = nodes().map { it.description }
                        told += behind.filter { text -> now.any { text in it } }
                    }
                }
                assertEquals(if (voice == 0) behind.toSet() else emptySet(), told, "$steps steps, the voice at $voice")
            }
        }
    }

    /** Words and no key for them: who hears nothing must not have to find out that there are any. */
    @Test
    fun aPhoneThatCannotPlayTheRecordingSaysItInWords() {
        loudPhone()
        val audio = QuietAudio(0L)
        val desk = BenchDesk(bench, BenchFixture.TONE)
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

    private fun inLanguages(
        form: Bench.Form,
        atMs: Long = START,
        languages: Map<String, Lexicon> = this.languages,
        play: SpokenScreen.(Lexicon) -> Unit,
    ) {
        for ((language, words) in languages) {
            loudPhone()
            val desk = BenchDesk(bench, atMs)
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

    private fun roomsInLanguages(play: SpokenScreen.(Lexicon) -> Unit) {
        for ((language, words) in languages) {
            loudPhone()
            val desks = listOf(office, officeAgain, garage).map { BenchDesk(it.bench) }
            val rooms = RoomsDesk(desks.first())
            val others = desks.drop(1).toPersistentList()
            spokenScreen({
                benchWords(language) {
                    roomsPage(rooms, others, roomsPhone(), ::sentBy) {
                        said += it
                        desks.first().missed(it)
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

    private fun SpokenScreen.voiceDown(words: Lexicon) = swipe(words.text(P62Words.VOICE), up = false, times = 10)

    /** Whoever swipes from thing to thing meets the [names] one after the other. */
    private fun SpokenScreen.inOrder(
        names: List<String>,
        seen: String,
    ) {
        val order =
            nodes()
                .sortedWith(
                    compareBy(
                        { it.config.getOrNull(SemanticsProperties.TraversalIndex) ?: 0f },
                        { it.boundsInRoot.top },
                        { it.boundsInRoot.left },
                    ),
                ).map { it.description.ifEmpty { it.label } }
        val at =
            names.map { name ->
                val begins = name.substringBefore('{')
                order.indexOfFirst { said ->
                    said.lines().any { it == name || (begins != name && it.startsWith(begins)) }
                }
            }
        assertTrue(-1 !in at && at == at.sorted(), "$seen: $names stand at $at in $order")
    }

    private fun slip(words: Lexicon) =
        knownHours.first().let { words.text(P62Words.HOUR, "text" to it.text, "time" to it.clock.format()) }

    private val languages = listOf("en", "hi", "hi-Latn").associateWith(Words::of)
}
