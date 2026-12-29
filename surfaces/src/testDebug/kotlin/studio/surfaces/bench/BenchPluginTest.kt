package studio.surfaces.bench

import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.bench.Bench
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundSide
import studio.script.model.story.SoundTable
import studio.script.model.words.P62Words
import studio.surfaces.SpokenScreen
import studio.surfaces.ToolSession
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import kotlin.test.assertEquals

/** The title of Phase 62 on the mounted bench: the game gets what was pressed, and nothing else. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BenchPluginTest {
    private val porch = AssetId("porch")
    private val stair = AssetId("stair")
    private val attic = AssetId("attic")
    private val missed = mutableListOf<SessionState>()

    @Before fun aPhoneThatCanBeHeard() = loudPhone()

    @Test
    fun everyQuestionTakesItsOwnKindOfAnswerAboutItsOwnRecording() =
        ToolSession("p62").use { phone ->
            val card = Card()
            val plugin = plugin(phone, card)
            assertEquals("bench", plugin.kind)
            phone.ask(plugin, Bench.moment(porch, 5_600L)) { mark(5.6f, "Second 5.6") }
            phone.ask(plugin, Bench.moment(stair, 6_400L)) { mark(6.4f, "Second 6.4") }
            phone.ask(plugin, Bench.side(attic, SoundSide.LEFT)) {
                progress("Turn your head", -100f)
                key("From the left")
            }
            phone.ask(plugin, Target.Time(StoryClock(971), StoryClock(971))) {
                progress(PLACE, 9.5f)
                press("The big bell, every day, 16:12")
                key("This is it: 16:11")
            }
            spokenScreen({ benchWords { plugin.Surface(phone.request(plugin), Sent()) } }) {
                press("Una, 3 Mar, 17:05")
            }
            phone.ask(plugin, Target.File(porch)) {
                assertEquals(1, nodes().count { it.label == "This is it: Una, 3 Mar, 17:05" }, "as it was left")
                press("Una, 3 Mar, 17:03")
                key("This is it: Una, 3 Mar, 17:03")
            }
            assertEquals(0 to 0, card.shown to missed.size)
            spokenScreen({ plugin.Surface(phone.request(plugin), Sent()) }) { nodes() }
            assertEquals(1, card.shown.coerceAtMost(1), "the last question has no bench")
        }

    /** A phone with a reader, no finger and no look: each question from open to its answer, by what the bench tells him. */
    @Test
    fun theReaderAloneSolvesTheWholeTitleInThreeLanguages() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.getSystemService(AccessibilityManager::class.java)).setTouchExplorationEnabled(true)
        for (language in listOf("en", "hi", "hi-Latn")) {
            val words = Words.of(language)
            ToolSession("p62").use { phone ->
                val plugin = plugin(phone, Card())

                fun solve(
                    answer: Target,
                    key: String,
                    play: SpokenScreen.() -> Unit,
                ) = phone.ask(plugin, answer, language) {
                    play()
                    nodes()
                    advance(MEANT)
                    press(words.text(key).substringBefore('{'))
                }
                for ((moment, sound) in listOf(
                    Bench.moment(porch, 5_600L) to "A long rumble",
                    Bench.moment(stair, 6_400L) to "The hum trips",
                )) {
                    solve(moment, P62Words.ANSWER) {
                        swipe(words.text(P62Words.VOICE), up = false, times = 10)
                        nextUntil(words, sound)
                        press(words.text(P62Words.MARK))
                    }
                }
                solve(Bench.side(attic, SoundSide.LEFT), P62Words.FROM_LEFT) {
                    nextUntil(words, "A deep voice")
                    val left = "${words.text(P62Words.VOICE)}, ${words.text(P62Words.LEFT)}: A deep voice"
                    assertEquals(1, nodes().count { left in it.description }, left)
                    swipe(words.text(P62Words.TURN), up = false, times = 2)
                }
                solve(Target.Time(StoryClock(971), StoryClock(971)), P62Words.ANSWER) {
                    nextUntil(words, "One heavy stroke of metal")
                    press("The big bell")
                }
                solve(Target.File(porch), P62Words.ANSWER) {
                    fun hums() = nodes().map { it.label }.filter { "hum" in it }
                    val here = hums().single()
                    press("17:05")
                    assertEquals(listOf(here, "A hum with a thin tone that rubs against it"), hums())
                    press("17:03")
                    assertEquals(listOf("The same deep, even hum", "A deep, even hum"), hums())
                }
            }
        }
    }

    /** A place that no option knows is a miss: the pin grows hollow, the game hears of it, and nothing is sent. */
    @Test
    fun aPlaceThatNoAnswerKnowsIsAMissAndStaysToBeSeen() =
        ToolSession("p62").use { phone ->
            val memory = BenchMemory()
            val plugin = plugin(phone, Card(), memory)
            val before = phone.state
            phone.ask(plugin, Bench.moment(porch, 6_000L)) {
                mark(2f, "Second 2")
                assertEquals(listOf(before), missed)
                assertEquals(before.committedInputs, phone.state.committedInputs)
                assertEquals(true, memory.desk(porch)?.mark?.hollow)
                mark(6f, "Second 6")
            }
        }

    /** What the question about the cut had turned down is the very thing that the one about the hour asks for. */
    @Test
    fun aNewQuestionBeginsWithTheWholeRecordingAndTheSameOneAsItWasLeft() =
        ToolSession("p62").use { phone ->
            val memory = BenchMemory()
            val plugin = plugin(phone, Card(), memory)
            val left = Hands(voice = 0f, behind = 0f)
            phone.ask(plugin, Bench.moment(porch, 5_600L)) { mark(5.6f, "Second 5.6") }
            val page: @Composable () -> Unit = { benchWords { plugin.Surface(phone.request(plugin), Sent()) } }
            spokenScreen(page) {
                nodes()
                checkNotNull(memory.desk(stair)).set(left)
                mark(2f, "Second 2")
            }
            val desk = checkNotNull(memory.desk(stair))
            phone.ask(plugin, Bench.moment(stair, 6_400L)) {
                assertEquals(left, desk.hands, "asked again after a wrong answer")
                mark(6.4f, "Second 6.4")
            }
            phone.ask(plugin, Bench.side(attic, SoundSide.LEFT)) {
                progress("Turn your head", -100f)
                key("From the left")
            }
            spokenScreen(page) {
                nodes()
                assertEquals(Hands(), desk.hands)
                assertEquals(6_400L to 6_400L, desk.reel.placeMs to desk.mark.pinMs)
            }
        }

    @Test
    fun whatTheBenchCannotCarryIsAskedOnTheCard() {
        val note = BenchFixture.bench
        val middle = note.layers.map { it.copy(right = it.left) }
        val flat = SoundBench(note.note, note.file, note.lengthMs, middle, emptyList())
        val side = Bench.side(note.note, SoundSide.LEFT)
        val room = Target.File(garage.bench.note)
        assertEquals(listOf(1, 0), listOf(cards(side), cards(side, note)), "a recording that was never taken apart")
        assertEquals(1, cards(side, flat), "a voice in the middle has no side")
        assertEquals(1, cards(room, note), "nothing to lay beside it")
        assertEquals(0, cards(room, note, garage.bench))
    }

    /** How often the card stood there for a question about the note, in an episode with these [benches]. */
    private fun cards(
        answer: Target,
        vararg benches: SoundBench,
    ): Int =
        ToolSession { asking(it, answer, benches.toList()) }.use { phone ->
            val card = Card()
            val plugin = plugin(phone, card)
            spokenScreen({ benchWords { plugin.Surface(phone.request(plugin), Sent()) } }) { nodes() }
            card.shown
        }

    private fun asking(
        source: EpisodePack,
        answer: Target,
        benches: List<SoundBench>,
    ): EpisodePack {
        val note = BenchFixture.bench.note
        val room = source.ops.filterIsInstance<Op.Enter>().first { it.context is OpContext.InThread }
        val peer = source.ops.firstNotNullOf { it as? Op.Say }.from
        val sent =
            (listOf(note) + benches.map { it.note }).distinct().map {
                Op.Say(peer, Body.Media("voice", seconds = 10, transcript = "It rang", assets = listOf(it)))
            }
        val ops = listOf(room) + sent + Op.Ask(0) + Op.Lock("End", true)
        val option = OptionDef("Here", targets = listOf(answer))
        val prompt = InteractionDef(Presentation.TOOL, "bench", Resolution.RETRY, "Where?", null, listOf(option))
        val direction =
            mapOf(
                "choice.${ops.indexOf(Op.Ask(0))}" to JsonObject(mapOf("reference" to JsonPrimitive(note.value))),
                SoundTable.TABLE.name to SoundTable.TABLE.encode(SoundTable(benches, emptyList())),
            )
        return EpisodePack(source.header, ops, listOf(prompt), direction = direction).withHashes()
    }

    private fun plugin(
        phone: ToolSession,
        card: Card,
        memory: BenchMemory = BenchMemory(),
    ): BenchPlugin {
        val quiet = BenchFixture.phone(wish = false)
        val blind = BenchPhone(quiet.sounds, quiet.rooms, { _, _, _ -> null }, quiet.titleSilent, quiet.words)
        return BenchPlugin(phone.session, phone.pack, blind, card, memory)
    }

    private fun ToolSession.request(plugin: SurfacePlugin) =
        SurfaceRequest(plugin.kind, checkNotNull(state.interaction))

    /** Presses until [answer] is sent, plays it, and keeps the old page up for as long as the game needs. */
    private fun ToolSession.ask(
        plugin: SurfacePlugin,
        answer: Target,
        language: String = "en",
        press: SpokenScreen.() -> Unit,
    ) {
        val host = Sent()
        val request = request(plugin)
        spokenScreen({
            CompositionLocalProvider(LocalAnswerMiss provides { missed += it }) {
                benchWords(language) { plugin.Surface(request, host) }
            }
        }) {
            val question = request.interaction.prompt
            assertEquals(
                1,
                nodes().count { question in it.label || question in it.description },
                "asked in plain sight",
            )
            press()
            assertEquals(listOf(answer), host.sent)
            play(Input.Submit(request.interaction.index, answer))
            nodes()
        }
    }

    private fun SpokenScreen.mark(
        second: Float,
        spoken: String,
    ) {
        progress(PLACE, second)
        pick("Mark here")
        nodes()
        advance(MEANT)
        press("This is it: $spoken")
    }

    private fun SpokenScreen.key(label: String) {
        nodes()
        advance(MEANT)
        pick(label)
    }

    private fun SpokenScreen.progress(
        name: String,
        to: Float,
    ) {
        val node = nodes().single { it.description == name }
        check(
            node.config
                .getOrNull(SemanticsActions.SetProgress)
                ?.action
                ?.invoke(to) == true,
        )
    }

    private class Sent : SurfaceHost<Target> {
        val sent = mutableListOf<Target>()

        override fun submit(target: Target) {
            sent += target
        }

        override fun choose(optionIndex: Int): Unit = error("The bench has no list")

        override fun dismiss(): Unit = error("Nobody closed it")
    }

    private class Card : SurfacePlugin {
        override val kind = "list"
        var shown = 0
            private set

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) {
            shown++
        }
    }

    private companion object {
        const val PLACE = "Place in the recording"
        const val MEANT = 500L
    }
}
