package studio.engine.casefile

import studio.engine.query.CaseFile
import studio.engine.query.CaseFile.MomentKind
import studio.engine.query.visibleFragment
import studio.engine.session.History
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.AttemptState
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Anchor
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.Threads
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class CaseProofsTest {
    @Test
    fun aProofThatWearsThePatienceOutLeavesNoTrace() {
        val packs = listOf(hearing(ChoiceResult.WRONG))
        val wrong = listOf("P01", "P02", "P04").map(::PinId)
        // In the end he names nobody, for a name would be in the file.
        val season = FourDays(mapOf("Whom do you suspect" to NOBODY_YET), packs, wrong).play()
        val evening = season.evenings.single()
        val index = packs.single().interactions.lastIndex
        val asked = evening.journal.inputs.indexOfFirst { it is Input.Present }
        assertEquals(
            AttemptState.EXHAUSTED,
            evening.world.pending
                .attempt(index)
                .state,
        )
        assertEquals(wrong.size, evening.journal.inputs.count { it is Input.Present })
        val history = History(evening.title()) { packs.single() }
        val before = season.book(evening.frame(asked), history).caseFile()
        assertEquals(FourDays.FIRST, before.proved.size)
        for (frame in evening.frames().filter { it.view.revealed > evening.steps[asked].world.seq }) {
            assertEquals(before, season.book(frame, history).caseFile(), "row ${frame.view.revealed}")
        }
    }

    @Test
    fun aProofThatHoldsStandsOnThePaperThatDidIt() {
        val packs = listOf(hearing(ChoiceResult.PARTIAL))
        val season = FourDays(days = packs, shown = listOf("P02", "P01", "P03").map(::PinId)).play()
        val evening = season.evenings.single()
        val history = History(evening.title()) { packs.single() }
        val files = evening.frames().map { season.book(it, history).caseFile() }.toList()
        assertEquals(listOf(NONE, FourDays.FIRST, FourDays.SECOND), files.map { it.proved.size }.distinct())
        val last = files.last()
        assertEquals(
            listOf(last.exhibits.single { it.pin == PinId("P03") }.number),
            last.proved
                .last()
                .exhibits
                .toList(),
        )
        assertEquals(
            PROMPT to "One lamp",
            last.proved
                .last()
                .answer
                .run { asked to said },
        )
        val day = last.days.single().moments
        assertEquals(
            listOf("A key tag", "Sign-in sheet", "Corridor photo"),
            day
                .filter {
                    it.kind == MomentKind.FOUND
                }.map { it.words },
        )
        assertEquals(SIX, day.size)
    }

    @Test
    fun aCaseIsProvedOnceTheListenerHasSaidSo() {
        val roads =
            listOf(
                emptyMap<String, Int>() to FourDays.SECOND,
                mapOf(FourDays.CUPBOARD to FourDays.NOT_TARN) to FourDays.SECOND,
                mapOf(FourDays.CUPBOARD to WRONG) to FourDays.FIRST,
                mapOf(FourDays.KEY to NOBODY) to FourDays.FIRST,
            )
        for ((road, cases) in roads) {
            val days = FourDays(road)
            val season = days.play()
            val history = History(days.title) { FourDays.packs[it.episode.dec()] }
            var proved = NONE
            for (evening in season.evenings) {
                val told = evening.told()
                for (frame in evening.frames()) {
                    val file = season.book(frame, history).caseFile()
                    val now = proved + told.count { it <= frame.view.revealed }
                    assertEquals(now, file.proved.size, "${frame.episode} at row ${frame.view.revealed}")
                    assertEquals(now, file.days.flatMap { it.moments }.count { it.kind == MomentKind.PROVED })
                }
                proved += told.size
            }
            assertEquals(cases, proved)
        }
    }

    /** In the room it holds as much as in a chat. Who lays nothing down has proved nothing, whatever the writer calls right. */
    @Test
    fun aPaperThatHeLaysDownInAHearingIsProvedToo() {
        val chat = proved("case", START)
        assertEquals(listOf("Wick, with the second key"), chat.map { it.answer.said })
        assertEquals(TWO, chat.single().exhibits.size)
        for (tool in listOf("exhibit", "chain")) {
            assertEquals(chat, proved(tool, START), tool)
            assertEquals(emptyList(), proved(tool, WRONG), tool)
            assertEquals(emptyList(), proved(tool, NOTHING), "$tool, and nothing laid down")
        }
    }

    /** The first day with its case put as [tool], and he takes [option]. The last one is to say that he has nothing. */
    private fun proved(
        tool: String,
        option: Int,
    ): List<CaseFile.Fact> {
        val day = FourDays.packs.first()
        val asked =
            day.interactions.map {
                if (it.tool != "case") return@map it
                InteractionDef(
                    it.present,
                    tool,
                    it.resolve,
                    it.prompt,
                    it.anchor,
                    it.options + OptionDef("Nothing yet"),
                )
            }
        val pack = day.with(asked)
        val days = FourDays(mapOf(FourDays.CUPBOARD to option), listOf(pack))
        val evening = days.play().evenings
        return days
            .play()
            .book(evening.single().frame(), History(days.title) { pack })
            .caseFile()
            .proved
    }

    /** The row with which the reaction to each right case is over. A sealed case is none. */
    private fun Evening.told(): List<Int> =
        journal.inputs
            .withIndex()
            .filter { (_, input) ->
                input is Input.Submit && !isSealed(input)
            }.mapNotNull { (at, input) ->
                val index = (input as Input.Submit).interaction
                val option = assertNotNull(world.pending.attempt(index).settled)
                val right = pack.interactions[index].options[option].result == ChoiceResult.RIGHT
                val own = steps[at.inc()].emits.filterIsInstance<Emit.ItemAdded>().takeWhile { it.pc == null }
                own
                    .last()
                    .item.seq
                    .takeIf { right }
            }

    private fun Evening.isSealed(input: Input.Submit) = FourDays.ONCE in pack.interactions[input.interaction].prompt

    @Test
    fun aCaseMadeWithASentenceStandsOnNoPaper() {
        val days = FourDays(labels = true)
        val season = days.play(through = FourDays.FIRST)
        val history = History(days.title) { FourDays.packs[it.episode.dec()] }
        val fact =
            season
                .book(season.evenings.single().frame(), history)
                .caseFile()
                .proved
                .single()
        assertEquals("Wick, with the second key", fact.answer.said)
        assertEquals(emptyList(), fact.exhibits.toList())
    }

    @Test
    fun aPaperComesFromTheOneWhoWroteLastAndNotFromHimself() =
        assertEquals(TICKET, origin(Op.Say(ContactId("ash"), Body.Text("Show me."))))

    @Test
    fun aPaperNeverComesFromAnotherConversation() {
        val elsewhere = Op.Say(ContactId("olm"), Body.Text("Where are you?"))
        val here = Op.Enter(OpContext.InThread(ThreadId("tarn")))
        assertEquals(TICKET, origin(Op.Enter(OpContext.InThread(ThreadId("olm"))), elsewhere, here))
    }

    /** Who the ticket of the first day comes from, and with which words, when [more] stands right before it. */
    private fun origin(vararg more: Op): Pair<String?, String> {
        val day = FourDays.packs.first()
        val at = day.ops.indexOfFirst { (it as? Op.Grant)?.pin == PinId("P04") }
        val ops = day.ops.take(at) + more + day.ops.drop(at)
        val direction = day.direction - Threads.TABLE.name
        val pack =
            day.run {
                EpisodePack(header, ops, interactions, pages, pins, places, assets, direction, infoPages, tables)
            }
        val days = FourDays(days = listOf(pack), labels = true)
        val season = days.play()
        val frame = season.evenings.single().frame()
        val book = season.book(frame, History(days.title) { pack })
        val paper = book.caseFile().exhibits.last()
        val rows =
            frame.view.raw.threads
                .getValue(assertNotNull(paper.thread))
                .items
        return paper.from to (rows.single { it.seq == paper.row } as Item.Bubble).visibleFragment()
    }

    private fun Evening.title() = FourDays().title.also { check(it.manifest.id == pack.header.title) }

    /** The first day, and in the end somebody wants to see a paper. */
    private fun hearing(nearly: ChoiceResult): EpisodePack {
        val day = FourDays.packs.first()
        val chat = ThreadId("olm")
        val patience =
            OptionDef(
                "Too late",
                result = ChoiceResult.WRONG,
                pins = listOf(PinId("P01"), PinId("P04")),
                outcome = listOf(no),
            )
        val half = OptionDef("Nearly", result = nearly, pins = listOf(PinId("P02")), outcome = listOf(no))
        val right =
            OptionDef(
                "One lamp",
                pins = listOf(PinId("P03")),
                outcome = listOf(Op.Say(ContactId("olm"), Body.Text("Yes."))),
            )
        val options = listOf(right, half, patience)
        val ask =
            InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, PROMPT, Anchor.LastFromContact(chat), options)
        val at = FourDays.op(FourDays.FIRST, "Keep the sheet.").op
        val ops = day.ops.take(at) + Op.Ask(day.interactions.size) + day.ops.drop(at)
        return EpisodePack(
            day.header,
            ops,
            day.interactions + ask,
            day.pages,
            day.pins,
            day.places,
            day.assets,
            day.direction,
            day.infoPages,
            day.tables,
        )
    }

    private companion object {
        const val NONE = 0
        const val START = 0
        const val TWO = 2
        const val NOTHING = 4
        const val WRONG = 2
        const val NOBODY = 3
        const val NOBODY_YET = 2
        const val SIX = 6
        const val PROMPT = "Show me that somebody was still here."
        val TICKET: Pair<String?, String> = "Tarn" to "The bus was late, so I stood there for a while."
        val no = Op.Say(ContactId("olm"), Body.Text("That says nothing."))
    }
}
