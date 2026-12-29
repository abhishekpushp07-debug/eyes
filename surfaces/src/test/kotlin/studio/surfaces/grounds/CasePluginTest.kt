package studio.surfaces.grounds

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.semantics.SemanticsProperties
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.Cases
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.words.P72Words
import studio.surfaces.SpokenScreen
import studio.surfaces.SpokenTarget
import studio.surfaces.ToolSession
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.plugin.TitlePictures
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CasePluginTest {
    @Test
    fun theClosingSaysThatItIsSaidAndNeverThatItIsRight() {
        val seen = listOf(RIGHT, WRONG).map(::closing)
        assertEquals(seen.first(), seen.last())
        assertEquals(listOf(NOTHING, CLIP), seen.first().map { it.first.count(String::isNotEmpty) }.distinct())
    }

    /** What he hears, feels and reads from the moment he says it until the story goes on. */
    private fun closing(paper: Int): List<Pair<List<String>, List<String>>> {
        val frames = mutableListOf<Pair<List<String>, List<String>>>()
        table {
            lay(paper)
            val before = phone.state.committedInputs
            screen.pick(sentence)
            felt.clear()
            repeat(FRAMES) {
                screen.advance(FRAME)
                val words = screen.nodes().map { (it.label + it.description).replace(name(paper), "") }
                frames.add(felt.toList() to words)
            }
            phone.time.advanceUntilIdle()
            assertEquals(before.inc(), phone.state.committedInputs)
        }
        return frames
    }

    @Test
    fun aRefusalClearsNothingAndTheTableCanBeSaidAgain() =
        table {
            lay(STRANGE)
            lay(RIGHT)
            screen.pick(sentence)
            felt.clear()
            pass(THINKS)
            assertNotNull(phone.state.interaction)
            assertTrue(felt.isEmpty())
            val now = screen.nodes()
            val spoken = now.single { SemanticsProperties.LiveRegion in it.config }.description
            assertTrue(spoken.endsWith("$LINE. ${name(STRANGE)}"), spoken)
            assertTrue(now.any { name(RIGHT) in it.label } && now.none { it.label == sentence })
            take(STRANGE)
            screen.pick(sentence)
            pass(THINKS + THINKS)
            assertNull(phone.state.interaction)
        }

    @Test
    fun afterTheThirdRefusalTheWritersWaysStandThereAndLayTheirPapers() =
        table {
            for (paper in listOf(STRANGE, RIGHT, WRONG)) {
                assertTrue(ways().isEmpty())
                lay(paper)
                screen.pick(sentence)
                pass(THINKS)
                if (paper == RIGHT) take(RIGHT)
            }
            assertEquals(listOf("Way 0", "Way 1"), ways())
            assertTrue(screen.nodes().any { name(STRANGE) in it.label }, "his table still lies there")
            screen.pick("Way 0")
            screen.advance(FRAME)
            val shown = screen.nodes().map { it.label + it.description }
            assertTrue(shown.any { name(RIGHT) in it } && shown.none { name(STRANGE) in it }, "$shown")
            assertNotNull(phone.state.interaction, "He sees the papers of that way before the story goes on")
            pass(THINKS + THINKS)
            assertNull(phone.state.interaction)
        }

    private fun Room.ways() = screen.nodes().map { it.label }.filter { it.startsWith("Way") }

    @Test
    fun twoQuickTapsSayItOnceAndOnlyAfterHeThought() =
        table {
            lay(RIGHT)
            val button = screen.nodes().first { it.clickable && it.label == sentence }
            val before = phone.state.committedInputs
            repeat(TAPS) { button.activate() }
            pass(FRAME)
            assertEquals(before, phone.state.committedInputs)
            pass(THINKS + THINKS)
            assertEquals(before.inc(), phone.state.committedInputs)
        }

    @Test
    fun whoLeavesTheTableFindsItAsItWas() =
        table {
            lay(RIGHT)
            open.value = false
            assertFalse(screen.nodes().any { it.clickable })
            open.value = true
            assertTrue(screen.nodes().any { name(RIGHT) in it.label })
        }

    @Test
    fun whoFetchedAPaperStandsInTheConversationAgainAndWhoNeverLeftIsNotMoved() {
        for (left in listOf(true, false)) {
            table {
                lay(STRANGE)
                screen.pick(lexicon.text(P72Words.LAY))
                if (left) screen.pick(lexicon.text(P72Words.FETCH)) else screen.pick(name(RIGHT))
                if (left) lay(RIGHT)
                take(STRANGE)
                screen.pick(sentence)
                pass(THINKS + THINKS)
                assertNull(phone.state.interaction)
                assertEquals(if (left) listOf(said()) else emptyList(), walked)
            }
        }
    }

    /** The last thing that he was told in the conversation behind the table. */
    private fun Room.said(): Pair<ThreadId, Int> {
        val room = phone.pack.ops.firstNotNullOf { (it as? Op.Enter)?.context as? OpContext.InThread }
        val last =
            phone.state.view
                .items(room)
                .last { it is Item.Bubble }
        return room.id to last.seq
    }

    @Test
    fun whatHeLaidLiesThereInItsOrderWhenThePhoneWasClosed() {
        val order = listOf(STRANGE, RIGHT)
        var kept: Map<String, List<Any?>> = emptyMap()
        table {
            order.forEach(::lay)
            assertEquals(order, onTheTable())
            kept = saved.performSave()
        }
        table { assertEquals(emptyList(), onTheTable()) }
        table(kept) { assertEquals(order, onTheTable()) }
    }

    private fun table(
        kept: Map<String, List<Any?>> = emptyMap(),
        play: Room.() -> Unit,
    ) = ToolSession(::caseFixture).use { phone ->
        val felt = mutableListOf<String>()
        val walked = mutableListOf<Pair<ThreadId, Int>>()
        val saved = SaveableStateRegistry(kept) { true }
        val open = mutableStateOf(true)
        val table = TablePhone(TitlePictures(phone.title, null), felt::add) { room, row -> walked.add(room to row) }
        val host = SpokenTarget()
        val plugin = CasePlugin(phone.session, phone.pack, table, host)
        var asked = assertNotNull(phone.state.interaction)
        val content: @Composable () -> Unit = {
            phone.session.state
                .collectAsState()
                .value.interaction
                ?.let { asked = it }
            val request = SurfaceRequest(plugin.kind, asked)
            CompositionLocalProvider(
                LocalStudioLexicon provides lexicon,
                LocalSaveableStateRegistry provides saved,
                LocalHapticPlayer provides { felt.add(it.toString()) },
            ) { if (open.value) plugin.Surface(request, host) }
        }
        spokenScreen(content) { Room(phone, this, felt, walked, open to saved).play() }
    }

    private class Room(
        val phone: ToolSession,
        val screen: SpokenScreen,
        val felt: MutableList<String>,
        val walked: List<Pair<ThreadId, Int>>,
        app: Pair<MutableState<Boolean>, SaveableStateRegistry>,
    ) {
        val open = app.first
        val saved = app.second
        val sentence = lexicon.text(P72Words.SAY, "name" to assertNotNull(Cases.board(phone.state)).listener)

        fun name(paper: Int): String = phone.pack.pins[paper].title

        fun lay(paper: Int) {
            screen.pick(lexicon.text(P72Words.LAY))
            screen.nodes().first { it.clickable && name(paper) in it.label }.activate()
        }

        fun take(paper: Int) {
            screen.nodes().first { it.description == away(paper) }.activate()
        }

        private fun away(paper: Int) = lexicon.text(P72Words.TAKE, "paper" to name(paper))

        /** The papers in the order in which they lie. */
        fun onTheTable(): List<Int> {
            val known = (RIGHT until PAPERS).associateBy(::away)
            return screen.nodes().mapNotNull { known[it.description] }
        }

        fun pass(ms: Long) {
            screen.advance(ms)
            phone.time.advanceUntilIdle()
            screen.advance(FRAME)
        }
    }

    private companion object {
        val lexicon = Words.of("en")
        const val RIGHT = 0
        const val WRONG = 1
        const val STRANGE = 2
        const val PAPERS = 3
        const val NOTHING = 0
        const val LINE = "And what is this?"
        const val CLIP = 1
        const val TAPS = 2
        const val FRAME = 16L
        const val THINKS = 700L
        const val FRAMES = 12

        fun caseFixture(source: EpisodePack): EpisodePack {
            val pins = source.pins.take(PAPERS)
            val room = source.ops.filterIsInstance<Op.Enter>().first { it.context is OpContext.InThread }
            val line = Op.Say(source.ops.firstNotNullOf { (it as? Op.Say)?.from }, Body.Text("Sit down."))
            val ops = listOf(room, line) + pins.map { Op.Grant(it.id) } + Op.Ask(NOTHING) + Op.Lock("End", true)
            val options =
                listOf(ChoiceResult.RIGHT, ChoiceResult.WRONG).mapIndexed { index, result ->
                    val ground = SetOf(setOf(Target.Pin(pins[index].id)))
                    OptionDef("Way $index", result = result, targets = listOf(Grounds(listOf(ground))))
                }
            val case = InteractionDef(Presentation.TOOL, Cases.KIND, Resolution.RETRY, "It was so.", null, options)
            val direction =
                mapOf(
                    "choice.${ops.indexOfFirst { it is Op.Ask }}" to
                        JsonObject(
                            mapOf("missLine" to JsonPrimitive(LINE)),
                        ),
                )
            return EpisodePack(source.header, ops, listOf(case), pins = pins, direction = direction).withHashes()
        }
    }
}
