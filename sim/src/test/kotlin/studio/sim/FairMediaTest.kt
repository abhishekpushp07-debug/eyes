package studio.sim

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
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
import studio.script.model.story.withTables
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Which way? The left one shows a film and an object. Then somebody asks about both. */
@Suppress("MagicNumber") // Seasons, and lines ten apart.
internal class FairMediaTest {
    private val title = LocalSimulation.mini.title
    private val mini = LocalPacks.mini.first().pack
    private val player = World.start(title, mini).player
    private val pin = mini.pins.first()
    private val left = FlagId("LEFT")
    private val still = """{"asset":"box-front","regions":[{"id":"lid"}]}"""
    private val model = """{"pin":"${pin.id}","asset":"box","stills":[$still]}"""
    private val film =
        FilmDef(
            AssetId("call"),
            FilmSize(100, 25, 960, 540),
            FilmStills(AssetId("call-poster"), FilmStrip(AssetId("call-strip"), 2, 2)),
        )

    private fun ask(vararg options: OptionDef) =
        InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Which?", null, options.toList())

    private fun touch(asset: String) = OptionDef("This", targets = listOf(Target.Hotspot(AssetId(asset), "lid")))

    /** [shown] stands before the two questions, on the left way only when [branch] is set. */
    private fun episode(
        shown: List<Op>,
        branch: Boolean,
    ): LoweredEpisode {
        val way = Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(left, false))), 2 + shown.size)
        val first = listOf(Op.Ask(0), if (branch) way else Op.Say(player, Body.Text("On.")))
        val ops = first + shown + listOf(Op.Ask(1), Op.Ask(2), Op.Lock("End", true))
        val ways = ask(OptionDef("Left", flags = listOf(left)), OptionDef("Right"))
        val seen = shown.indexOfFirst { (it as? Op.Say)?.body is Body.Media }.takeIf { it >= 0 }?.plus(2)
        val pack =
            EpisodePack(
                mini.header.copy(assetRefs = listOf(AssetRef("call", "clip", false, op = seen))),
                ops,
                listOf(ways, ask(touch("call")), ask(touch("box"))),
                pins = listOf(pin),
                direction = mapOf("model.9" to parse(model)),
            ).withTables(mapOf(FilmTable.NAME to FilmTable(listOf(film)).encode()))
        return LoweredEpisode(pack, OpSourceMap(ops.indices.map { SourceRef("e1.txt", it.inc() * 10) }))
    }

    private val both = listOf(Op.Say(player, Body.Media("video", caption = "Look")), Op.Grant(pin.id))

    @Test
    fun whatWasShownOnEveryRoadIsFair() =
        assertEquals(emptyList(), FairMedia(title, listOf(episode(both, branch = false))).unfair(50, 1))

    @Test
    fun aRoadRoundTheMessageThatShowsItIsFound() {
        val said = FairMedia(title, listOf(episode(both, branch = true))).unfair(50, 1)
        assertEquals(
            listOf("s1.e1:50 asks about film call", "s1.e1:60 asks about model box"),
            said.map {
                it.substringBefore(',')
            },
        )
        val some = said.map { it.substringAfter("and in ").substringBefore(" of 50 seasons").toInt() }
        assertTrue(some.all { it in 1..49 } && some.distinct().size == 1)
    }

    @Test
    fun whatNobodyEverShowsIsMissedInEverySeason() {
        val said = FairMedia(title, listOf(episode(listOf(Op.Say(player, Body.Text("Nothing."))), false))).unfair(20, 1)
        assertEquals(2, said.count { "in 20 of 20 seasons it was not there yet. Show it first." in it })
    }

    @Test
    fun aFilmOfAnEarlierEpisodeIsStillInItsChat() {
        val first = episode(both, branch = false)
        val header = first.pack.header.copy(episode = 2, assetRefs = emptyList())
        val second =
            with(
                first.pack,
            ) { EpisodePack(header, listOf(Op.Ask(1), Op.Lock("End", true)), interactions, direction = direction) }
        val season = listOf(first, LoweredEpisode(second, OpSourceMap(first.sources.refs.take(2))))
        assertEquals(emptyList(), FairMedia(title, season).unfair(20, 1))
        assertEquals(1, FairMedia(title, season.drop(1)).unfair(20, 1).size)
    }

    private fun parse(text: String) =
        kotlinx.serialization.json.Json
            .parseToJsonElement(text) as JsonObject
}
