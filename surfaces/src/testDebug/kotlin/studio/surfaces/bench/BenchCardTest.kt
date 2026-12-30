package studio.surfaces.bench

import androidx.compose.runtime.Composable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.bench.Bench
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
import studio.surfaces.ToolSession
import studio.surfaces.spokenScreen
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals

/** What a title without a fitting bench asks: the same question, on the card that every title has. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BenchCardTest {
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
            val plugin = BenchPlugin(phone.session, phone.pack, BenchFixture.phone(wish = false), card, BenchMemory())
            val request = SurfaceRequest(plugin.kind, checkNotNull(phone.state.interaction))
            spokenScreen({ benchWords { plugin.Surface(request, Sent()) } }) { nodes() }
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
}

/** The game as a tool sees it: it takes an answer and nothing else. */
internal class Sent : SurfaceHost<Target> {
    val sent = mutableListOf<Target>()

    override fun submit(target: Target) {
        sent += target
    }

    override fun choose(optionIndex: Int): Unit = error("The bench has no list")

    override fun dismiss(): Unit = error("Nobody closed it")
}

/** Counts how often the card would stand there. */
@Suppress("MagicNumber")
internal class Card : SurfacePlugin {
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
