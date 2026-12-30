package studio.sim

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.EndingId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.MeterChange
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.script.model.story.CaseTable
import studio.script.model.story.EndingTable
import studio.script.model.story.Mark
import studio.script.model.story.SuspectTable
import kotlin.test.Test
import kotlin.test.assertEquals

/** A question with one way for each entry, and the flags that way writes. */
private fun asks(
    vararg ways: String,
    resolve: Resolution = Resolution.COMMIT,
    tool: String? = null,
): InteractionDef {
    val options =
        ways.mapIndexed {
            at,
            flags,
            ->
            OptionDef("$at", flags = flags.split(' ').filter(String::isNotEmpty).map(::FlagId))
        }
    return InteractionDef(Presentation.REPLY, tool, resolve, "?", null, options)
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
    ): CarriedOver {
        val numbered =
            evenings.mapIndexed { at, evening ->
                evening.with { it.under(it.header.copy(episode = at.inc())) }
            }
        return carriedOver(title, numbered, ROUND)
    }

    private fun EpisodePack.under(header: PackHeader) =
        EpisodePack(header, ops, interactions, direction = direction, tables = tables)

    private fun CarriedOver.fates() =
        all.filter { it.what.episode == 1 }.associate { (what, fate, readers) ->
            what.name to (listOf(fate) + readers.map { it.episode }).joinToString(" ")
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
            mapOf("NEXT" to "READ 2", "LATE" to "AFTER 4", "LOST" to "NEVER", "TWICE" to "OVERWRITTEN"),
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
        assertEquals(mapOf("TWICE" to "OVERWRITTEN"), over(first, evening(second), last).fates())
    }

    @Test
    fun whatIsWrittenAgainOnTheEveningThatAsksCountsByItsOrder() {
        val first = evening(asks("TWICE", ""))
        val again = asks("TWICE", "TWICE")
        assertEquals(mapOf("TWICE" to "OVERWRITTEN"), over(first, evening(again, guard("TWICE", 2))).fates())
        assertEquals(mapOf("TWICE" to "READ 2"), over(first, evening(guard("TWICE", 1), again)).fates())
        val early = evening(guard("ELSE", 2), Op.Lock("Done", true), again)
        assertEquals(mapOf("TWICE" to "READ 3"), over(first, early, evening(guard("TWICE", 1))).fates())
    }

    @Test
    fun aProofCanFailAndAnOfferCanBeLeftSoNeitherIsSure() {
        val pin = PinId("P01")
        val wrong = OptionDef("n", pins = listOf(PinId("P02")), result = ChoiceResult.WRONG)
        val proof = proof(OptionDef("p", pins = listOf(PinId("P03")), flags = listOf(FlagId("TWICE"))), wrong)
        val first = evening(asks("TWICE", ""), Op.Grant(pin), proof(OptionDef("p", pins = listOf(pin))))
        val second = evening(proof, Op.Grant(pin, GrantMode.MANUAL))
        val last = evening(guard("TWICE", 1), proof(OptionDef("p", pins = listOf(pin))))
        val over = over(first, second, last)
        assertEquals(mapOf("TWICE" to "READ 3", "P01" to "READ 3"), over.fates())
        val told = over.decisions.map { "${it.episode}:${it.line} ${it.fate}" }
        assertEquals(listOf("1:1 READ", "2:1 READ"), told, "a proof with one good answer can go two ways, if it writes")
        val sure = evening(Op.Grant(pin))
        assertEquals("OVERWRITTEN", over(first, sure, last).fates()["P01"])
    }

    @Test
    fun aMeterIsToldApartByItsStepsAndItsDefinitionAsksForNothing() {
        fun steps(vararg by: Int): InteractionDef {
            val options = by.map { OptionDef("$it", meters = listOf(MeterChange(MeterId("rapport"), it))) }
            return InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "", null, options)
        }
        val up = steps(1, -1)
        val table = mapOf("bar" to JsonObject(mapOf("shows" to JsonPrimitive("rapport"))))
        val asking = evening().with { it.withTables(table) }
        assertEquals(mapOf("rapport" to "NEVER"), over(evening(up), evening()).fates(), "mini defines this meter")
        assertEquals(listOf(Reader(2)), over(evening(up), asking).decisions.single().readers)
        assertEquals(listOf(Reader(3)), over(evening(up), evening(steps(1, 1)), asking).decisions.first().readers)
    }

    private fun proof(vararg options: OptionDef) =
        InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, "", null, options.toList())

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
        val proof = proof(OptionDef("p", pins = listOf(pin)))
        val table = mapOf("later" to JsonObject(mapOf("when" to JsonPrimitive("ROW-END"))))
        val third = evening().with { it.withTables(table) }
        val plain = mapOf("ROW" to "READ 3", "END" to "READ 3", "P01" to "READ 2", "trust" to "NEVER")
        assertEquals(plain, over(first, evening(proof), third).fates())
        assertEquals(listOf("3 NEVER false"), over(first, evening(proof), third).choices())

        val rows = listOf(EndingTable.Row(FlagExpr.parse("END").getOrNull(), listOf(EndingTable.Settled(1, 1, 0))))
        for ((after, fate) in listOf(1 to "READ", ROUND to "READ", LAST to "AFTER")) {
            val endings = EndingTable(after, listOf(EndingTable.Ending(EndingId("e"), "E", rows)))
            val ended = title.copy(tables = mapOf(EndingTable.TABLE.name to EndingTable.TABLE.encode(endings)))
            val over = over(first, evening(), evening(), evening(), title = ended)
            assertEquals("$fate $after", over.fates()["END"])
            assertEquals("NEVER", over.fates()["ROW"])
            assertEquals(if (after <= ROUND) emptyList() else listOf("1 AFTER false", "3 AFTER false"), over.choices())
        }
    }

    /** Which answer lay in the envelope no flag has to say, and yet he reads it again. */
    @Test
    fun aSealedAnswerIsAskedForWhereItsEnvelopeIsOpened() {
        val guess = evening(asks("", ""), asks("", "", ""))

        fun opened(vararg at: Mark) =
            guess.with { pack ->
                val seals = CaseTable(listOf(CaseTable.Seal("guess", 1, at.toList())))
                pack.withTables(mapOf(CaseTable.TABLE.name to CaseTable.TABLE.encode(seals)))
            }

        fun told(vararg at: Mark) = over(opened(*at), evening(), evening(), evening(guard("X", 1))).choices()
        assertEquals(listOf("1 NEVER false", "2 NEVER false"), told())
        assertEquals(listOf("1 NEVER false"), told(Mark.Reached(3, 0)))
        assertEquals(listOf("1 NEVER false", "2 AFTER false"), told(Mark.Reached(4, 1)))
        assertEquals(listOf("1 NEVER false", "2 NEVER true"), told(Mark.Reached(1, 2)))
        val decision = over(opened(Mark.Reached(2, 0)), evening()).decisions.last()
        assertEquals(listOf(Reader(2, 1)), decision.readers)
    }

    /** A pack may hold the endings from their evening on. There they ask at the end and not from the beginning. */
    @Test
    fun theEndingsInAPackAskNoSoonerThanInTheTitle() {
        val row = EndingTable.Row(FlagExpr.parse("END").getOrNull())
        val endings = EndingTable(LAST, listOf(EndingTable.Ending(EndingId("e"), "E", listOf(row))))
        val table = mapOf(EndingTable.TABLE.name to EndingTable.TABLE.encode(endings))
        val early = evening().with { it.withTables(emptyMap(), pictures = table) }
        val over = over(evening(asks("END", "")), early, evening(), evening(), title = title.copy(tables = table))
        assertEquals(mapOf("END" to "AFTER 4"), over.fates())
    }

    @Test
    fun nothingIsCarriedIntoAnotherSeason() {
        val next =
            evening(guard("NEXT", 1)).with {
                EpisodePack(it.header.copy(season = SeasonId("s2")), it.ops, it.interactions)
            }
        assertEquals(mapOf("NEXT" to "NEVER"), over(evening(asks("NEXT", "")), next).fates())
    }

    /** The writer never asked for this question of every evening, so it is no forgotten choice of his. */
    @Test
    fun whomHeSuspectsTonightIsAChoiceOnlyWithAFlag() {
        val quiet = asks("", "", tool = SuspectTable.NIGHT)
        val named = asks("HIM", "", tool = SuspectTable.NIGHT)
        assertEquals(listOf("2 NEVER false"), over(evening(quiet, named), evening()).choices())
    }

    @Test
    fun thePracticeTitleOfFourEveningsHasThreeSmallChoicesAfterTwo() {
        val all = LocalPacks.read("titles/_fixtures/p72")
        val over = carriedOver(LocalSimulation.load("p72").title, all, 2)
        val said = over.small.map { "${it.episode}:${it.line} ${it.fate} ${it.today}" }
        val expected = listOf("1:12 AFTER true", "2:20 AFTER false", "2:28 NEVER false")
        assertEquals(expected, said, "the promise he made in line 12 is on his list at once")
        assertEquals(setOf(1, 2), over.all.map { it.what.episode }.toSet(), "nothing of the evenings after the round")
        assertEquals(listOf("2:28"), over.forgotten.map { "${it.episode}:${it.line}" })
        val guess = over.decisions.single { it.episode == 2 && it.line == 20 }
        assertEquals(listOf(10, 11, 14).map { Reader(LAST, it) }, guess.readers, "the envelope is opened on line 10")
        assertEquals(listOf("s1.e1", "s1.e2", "s1.e3", "s1.e4"), over.names)
    }

    @Test
    fun everyDecisionStandsWithItsLaterReadersAndTheFirstOneIsStillAskedForAtTheEnd() {
        val season = LocalPacks.read("titles/_fixtures/p75")
        val compiled = LocalSimulation.load("p75")
        val endings = mapOf(EndingTable.TABLE.name to EndingTable.TABLE.encode(compiled.endings()))
        val over = carriedOver(compiled.title.copy(tables = endings), season, season.size)
        val said = over.decisions.associate { it.episode to it.readers.map { at -> "${at.episode}:${at.line}" } }
        assertEquals(listOf("2:8", "2:12", "2:21", "2:26", "2:null", "3:3", "3:7"), said[1])
        assertEquals(listOf("2:null", "3:3", "3:7", "3:11"), said[2])
        assertEquals(emptyList(), over.forgotten)
    }

    private companion object {
        const val ROUND = 3
        const val LAST = 4
    }
}
