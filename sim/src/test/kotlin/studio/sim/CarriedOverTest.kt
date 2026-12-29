package studio.sim

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.kernel.EndingId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.MeterChange
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.script.model.story.EndingTable
import kotlin.test.assertEquals

/** A question with one way for each entry, and the flags that way writes. */
private fun asks(
    vararg ways: String,
    resolve: Resolution = Resolution.COMMIT,
): InteractionDef {
    val options =
        ways.mapIndexed {
            at,
            flags,
            ->
            OptionDef("$at", flags = flags.split(' ').filter(String::isNotEmpty).map(::FlagId))
        }
    return InteractionDef(Presentation.REPLY, null, resolve, "?", null, options)
}

@Suppress("MagicNumber") // Episodes, lines and doors of made-up evenings.
internal class CarriedOverTest {
    private val title = LocalSimulation.mini.title
    private val header =
        LocalSimulation.mini.episodes
            .first()
            .header

    /** Its operations stand on the lines 1, 2, 3 and so on. A question is its own operation here. */
    private fun evening(vararg parts: Any): LoweredEpisode {
        val questions = parts.filterIsInstance<InteractionDef>()
        val ops =
            parts.map { if (it is InteractionDef) Op.Ask(questions.indexOf(it)) else it as Op } + Op.Lock("Done", true)
        return LoweredEpisode(
            EpisodePack(header, ops, questions),
            OpSourceMap(ops.indices.map { SourceRef("e", it.inc()) }),
        )
    }

    private fun LoweredEpisode.with(change: (EpisodePack) -> EpisodePack) = copy(pack = change(pack))

    private fun guard(
        flag: String,
        to: Int,
    ) = Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(FlagId(flag), negated = false))), to)

    private fun over(
        vararg evenings: LoweredEpisode,
        title: TitlePack = this.title,
    ) = carriedOver(title, evenings.toList(), ROUND)

    private fun CarriedOver.fates() =
        all.filter { it.what.episode == 1 }.associate {
            it.what.name to
                "${it.fate} ${it.read}"
        }

    private fun CarriedOver.choices() = small.filter { it.episode == 1 }.map { "${it.line} ${it.fate} ${it.today}" }

    @Test
    fun readNextDayAndAfterTheRoundAndNeverAndWrittenOverAreFourDifferentThings() {
        val over =
            over(
                evening(asks("NEXT", ""), asks("LATE", ""), asks("LOST", ""), asks("TWICE", "")),
                evening(guard("NEXT", 1), asks("TWICE", "TWICE")),
                evening(guard("TWICE", 1)),
                evening(guard("LATE", 1)),
            )
        assertEquals(
            mapOf("NEXT" to "READ 2", "LATE" to "AFTER 4", "LOST" to "NEVER null", "TWICE" to "OVERWRITTEN 3"),
            over.fates(),
        )
        assertEquals(
            listOf("2 AFTER false", "3 NEVER false", "4 OVERWRITTEN false"),
            over.choices(),
            "the first one is remembered",
        )
    }

    @Test
    fun whoCameByAnotherRoadStillHasTheFirstOne() {
        val first = evening(asks("TWICE", ""))
        val last = evening(guard("TWICE", 1))
        val second = asks("TWICE", "TWICE")
        val ways =
            listOf(
                evening(guard("ELSE", 2), second),
                evening(asks("TWICE", "")),
                evening(asks("TWICE", "TWICE", resolve = Resolution.OPTIONAL)),
            )
        for (way in ways) assertEquals(mapOf("TWICE" to "READ 3"), over(first, way, last).fates())
        assertEquals(mapOf("TWICE" to "OVERWRITTEN 3"), over(first, evening(second), last).fates())
    }

    @Test
    fun aChoiceIsSmallWhenItsWaysCannotBeToldApart() {
        val over =
            over(
                evening(
                    asks("SAME", "SAME"),
                    asks("", ""),
                    asks("TODAY", ""),
                    guard("TODAY", 4),
                    asks("ONLY"),
                    asks("A SAME", "SAME"),
                ),
                evening(guard("SAME", 1), guard("ONLY", 2), guard("A", 3)),
            )
        assertEquals(listOf("1 NEVER false", "2 NEVER false", "3 NEVER true"), over.choices())
    }

    @Test
    fun aProofATableAndAnEndingAskAsWell() {
        val pin = PinId("P01")
        val options = listOf(OptionDef("a", meters = listOf(MeterChange(MeterId("trust"), 1))), OptionDef("b"))
        val first =
            evening(
                asks("ROW", "", "END"),
                Op.Grant(pin),
                InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "", null, options),
            )
        val proof =
            InteractionDef(
                Presentation.PROOF,
                null,
                Resolution.PATIENCE,
                "",
                null,
                listOf(OptionDef("p", pins = listOf(pin))),
            )
        val table = mapOf("later" to JsonObject(mapOf("when" to JsonPrimitive("ROW-END"))))
        val third = evening().with { it.withTables(table) }
        val plain = mapOf("ROW" to "READ 3", "END" to "READ 3", "P01" to "READ 2", "trust" to "NEVER null")
        assertEquals(plain, over(first, evening(proof), third).fates())
        assertEquals(listOf("3 NEVER false"), over(first, evening(proof), third).choices())

        val rows = listOf(EndingTable.Row(FlagExpr.parse("END").getOrNull(), listOf(EndingTable.Settled(1, 1, 0))))
        for ((after, fate) in listOf(ROUND to "READ", LAST to "AFTER")) {
            val endings = EndingTable(after, listOf(EndingTable.Ending(EndingId("e"), "E", rows)))
            val ended = title.copy(tables = mapOf(EndingTable.TABLE.name to EndingTable.TABLE.encode(endings)))
            val over = over(first, evening(), evening(), evening(), title = ended)
            assertEquals("$fate $after", over.fates()["END"])
            assertEquals("NEVER null", over.fates()["ROW"])
            assertEquals(if (after == ROUND) emptyList() else listOf("1 AFTER false", "3 AFTER false"), over.choices())
        }
    }

    @Test
    fun nothingIsCarriedIntoAnotherSeason() {
        val next =
            evening(guard("NEXT", 1)).with {
                EpisodePack(it.header.copy(season = SeasonId("s2")), it.ops, it.interactions)
            }
        assertEquals(mapOf("NEXT" to "NEVER null"), over(evening(asks("NEXT", "")), next).fates())
    }

    @Test
    fun thePracticeTitleOfFourEveningsHasThreeSmallChoicesAfterTwo() {
        val all = LocalPacks.read("titles/_fixtures/p72")
        val over = carriedOver(LocalSimulation.load("p72").title, all, 2)
        val said = over.small.map { "${it.episode}:${it.line} ${it.fate} ${it.today}" }
        assertEquals(listOf("1:12 AFTER false", "2:20 AFTER false", "2:28 NEVER false"), said)
        assertEquals(setOf(1, 2), over.all.map { it.what.episode }.toSet(), "nothing of the evenings after the round")
    }

    private companion object {
        const val ROUND = 3
        const val LAST = 4
    }
}
