package studio.sim

import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmTable
import kotlin.test.Test
import kotlin.test.assertEquals

/** The writer looks up every place the robots name. So each is a line of his script, never one of a book. */
@Suppress("MagicNumber") // Lines and seasons of made-up evenings.
internal class ThroughPlacesTest {
    private val title = LocalSimulation.mini.title
    private val first = LocalPacks.mini.first().pack
    private val player = World.start(title, first).player
    private val say = Op.Say(player, Body.Text("Behind the door"))

    private fun commit(vararg options: OptionDef) =
        InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "?", null, options.toList())

    private fun tool(vararg options: OptionDef) =
        InteractionDef(Presentation.TOOL, null, Resolution.RETRY, "?", null, options.toList())

    /** The sealed answer or the suspect of a night: the question stands in a book, and all the rest ten lines apart. */
    private fun asked(question: InteractionDef): LoweredEpisode {
        val ops = listOf(say, Op.Ask(0), say, Op.Lock("End", true))
        val lines = ops.indices.map { SourceRef("e1.txt", it.inc() * 10) }
        val refs = lines.take(1) + SourceRef("book/case.toml", 5) + lines.drop(2)
        return LoweredEpisode(EpisodePack(first.header, ops, listOf(question)), OpSourceMap(refs))
    }

    private fun play(evening: LoweredEpisode) = RobotRound(title, listOf(evening)).play(SimRequest("mini", 40, 1, null))

    @Test
    fun aSeasonThatStoodStillInABookIsNamedByTheLineOfTheScript() {
        val wrong = tool(OptionDef("No", result = ChoiceResult.WRONG))
        val stuck = play(asked(wrong))
        assertEquals(
            setOf(30),
            stuck.episodes
                .single()
                .stuck
                .map { it.line }
                .toSet(),
        )
    }

    @Test
    fun anAnswerInABookIsNamedByTheLineOfTheScript() {
        val nowhere = OptionDef("Show it", targets = listOf(Target.Pin(PinId("nowhere"))))
        val question = tool(OptionDef("Open", targets = listOf(Target.Pick(0))), nowhere)
        val laid = play(asked(question))
        assertEquals(listOf(OpenAnswer(30, 2)), laid.episodes.single().unanswered)
        assertEquals(listOf("s1.e1:30, option 2 is never given"), laid.unfinished)
    }

    @Test
    fun aFilmThatABookAsksAboutTooEarlyIsNamedByTheLineOfTheScript() {
        val film = OptionDef("This", targets = listOf(Target.Hotspot(AssetId("call"), "lid")))
        val stills = FilmStills(AssetId("call-poster"), FilmStrip(AssetId("call-strip"), 2, 2))
        val films = FilmTable(listOf(FilmDef(AssetId("call"), FilmSize(100, 25, 960, 540), stills)))
        val evening = asked(commit(film))
        val table = mapOf(FilmTable.TABLE.run { name to encode(films) })
        val laid = play(evening.copy(pack = evening.pack.withTables(emptyMap(), table)))
        assertEquals("s1.e1:30 asks about film call", laid.unfinished.single().substringBefore(","))
    }
}
