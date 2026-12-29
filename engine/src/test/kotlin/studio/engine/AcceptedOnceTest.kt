package studio.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.save.CurrentEpisode
import studio.engine.save.SavedJournal
import studio.engine.session.ReplayCodes
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Vm
import studio.engine.vm.history
import studio.engine.vm.words
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.model.CanonicalJson
import studio.script.model.ir.Body
import studio.script.model.ir.ClaimId
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart
import studio.script.model.ir.Phrase
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * What was accepted once is never judged again. Each case answers on one script and is read back on an update of it, as a
 * running evening out of its save file and as a finished one out of its codes.
 */
@Suppress("MagicNumber")
internal class AcceptedOnceTest {
    private val fixture = sample()
    private val title = fixture.first
    private val thread = title.cast.threads.first()
    private val alpha = said("alpha")
    private val beta = said("beta")
    private val paper = Target.File(AssetId("paper"))

    private fun said(words: String) = Target.Message(thread.id, words)

    private fun range(
        from: Int,
        to: Int,
    ) = Target.Time(StoryClock(from), StoryClock(to))

    private fun first(
        interaction: InteractionDef,
        vararg lines: String = arrayOf("alpha one", "beta two"),
    ) = pack(lines.toList(), listOf(Op.Ask(0)), listOf(interaction))

    private fun pack(
        lines: List<String>,
        ops: List<Op>,
        questions: List<InteractionDef> = emptyList(),
        pages: List<PageDef> = emptyList(),
        pins: List<PinDef> = emptyList(),
    ): EpisodePack {
        val said = lines.map { Op.Say(thread.members.last(), Body.Text(it)) }
        val all = listOf(Op.Enter(OpContext.InThread(thread.id))) + said + ops + Op.Lock("End", true)
        return EpisodePack(fixture.second.header, all, questions, pages, pins).withHashes()
    }

    private fun ask(
        tool: String,
        vararg options: List<Target>,
    ): InteractionDef {
        val answers = options.mapIndexed { number, targets -> OptionDef("Option $number", targets = targets) }
        return InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Which?", null, answers)
    }

    /** Both ways back give the same evening. The caller says what must be true of it. */
    private fun readBack(
        before: EpisodePack,
        after: EpisodePack,
        vararg inputs: Input,
        holds: (World, String) -> Unit,
    ) {
        assertEquals(before.header.structureHash, after.header.structureHash)
        var world = Vm.run(before, World.start(title, before)).world
        var journal = Journal()
        for (input in inputs) {
            val step = assertNotNull(Vm.apply(before, world, input).getOrNull(), "$input")
            journal = journal.append(input, world, step)
            world = step.world
        }
        holds(world, "before")
        val saved = CanonicalJson.encode(SavedJournal, journal).decodeToString()
        val running = Replayer.replay(after, World.start(title, after), Json.decodeFromString(SavedJournal, saved))
        holds(assertIs<ReplayResult.Finished>(running, "$running").step.world, "running")
        val result = assertNotNull(world.result)
        val codes = ReplayCodes(title, before, result).record(CurrentEpisode(world.episode, "", "", journal = journal))
        val read = assertNotNull(ReplayCodes(title, after, result.copy(replay = codes)).journalOrNull())
        holds(assertNotNull(Replayer.history(after, World.start(title, after), read)), "finished")
    }

    private fun assertOption(
        expected: Int,
        given: Target,
        before: EpisodePack,
        after: EpisodePack,
    ) = readBack(before, after, Input.Submit(0, given)) { world, name ->
        assertEquals(expected, world.pending.attempt(0).settled, "$name $given")
    }

    @Test
    fun aThingWithoutWordsKeepsItsOptionWhereverItWent() {
        val elsewhere = Target.Thread(ThreadId("elsewhere"))
        for (thing in listOf(paper, elsewhere)) {
            val before = first(ask("exhibit", listOf(alpha), listOf(thing, beta)))
            assertOption(1, thing, before, first(ask("exhibit", listOf(alpha), listOf(beta))))
            assertOption(1, thing, before, first(ask("exhibit", listOf(alpha, thing), listOf(beta))))
        }
    }

    @Test
    fun narrowerLimitsMoveNoAnswer() {
        val early = listOf(range(600, 660))
        val hours = first(ask("timeline", early, listOf(range(660, 720))))
        val marked = range(670, 680)
        assertOption(1, marked, hours, first(ask("timeline", early, listOf(range(690, 720)))))
        assertOption(1, marked, hours, first(ask("timeline", listOf(range(600, 690)), listOf(range(660, 720)))))
        val clip = AssetId("clip")
        val film = { within: Int -> first(ask("film", listOf(Moment(clip, 9)), listOf(Moment(clip, 100, within)))) }
        assertOption(1, Moment(clip, 105), film(10), film(3))
    }

    @Test
    fun correctedWordsMoveNoArgument() {
        val claim = ClaimId("claim")
        val cross = { words: String ->
            first(
                ask("cross", listOf(Target.Against(claim, alpha)), listOf(Target.Against(claim, said(words)))),
                "alpha one",
                words,
            )
        }
        assertOption(1, Target.Against(claim, said("beta two")), cross("beta two"), cross("beta too"))
        val terms = { barred: String -> ClauseTarget(listOf("left"), ClauseTerms(bars = listOf(barred))) }
        val before = first(ask("composer", listOf(terms("came")), listOf(ClauseTarget(listOf("came")))))
        val after = first(ask("composer", listOf(terms("stayed")), listOf(ClauseTarget(listOf("came")))))
        assertOption(1, ClauseTarget(listOf("came")), before, after)
    }

    /** What he tried and nobody took does not become the right answer overnight. */
    @Test
    fun aMissStaysAMiss() {
        val before = first(ask("exhibit", listOf(alpha), listOf(beta)))
        val after = first(ask("exhibit", listOf(alpha), listOf(beta, paper)))
        readBack(before, after, Input.Submit(0, paper), Input.Submit(0, said("alpha one"))) { world, name ->
            assertEquals(0, world.pending.attempt(0).settled, name)
            assertEquals(1, world.pending.attempt(0).misses, name)
        }
    }

    @Test
    fun silenceIsNotAskedForItsReasonAgain() {
        val question =
            InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Now?", null, List(2) { OptionDef("$it") })
        val timed = { fields: Map<String, Int> ->
            val timing = JsonObject(fields.mapValues { JsonPrimitive(it.value) })
            val plain = first(question)
            EpisodePack(plain.header, plain.ops, listOf(question), direction = mapOf("choice.3" to timing)).withHashes()
        }
        val second = timed(mapOf("deadline" to 10, "onTimeout" to 1))
        val nobody = timed(mapOf("deadline" to 10))
        val first = timed(mapOf("deadline" to 10, "onTimeout" to 0))
        for ((before, option) in listOf(second to 1, nobody to null)) {
            for (after in listOf(first, timed(emptyMap()))) {
                readBack(before, after, Input.Timeout(0)) { world, name ->
                    assertEquals(option, world.pending.attempt(0).settled, name)
                }
            }
        }
    }

    /** The bank is drawn anew when any hour of the episode changes. A corrected answer was still the right one. */
    @Test
    fun aSignedPageKeepsItsWordsAndItsScore() {
        val page = { right: String, bank: List<String> ->
            val lines =
                listOf(listOf(PagePart.Text("He came at "), PagePart.Blank(right)), listOf(PagePart.Blank("home")))
            pack(listOf("alpha one"), listOf(Op.Page(0)), pages = listOf(PageDef(lines, bank)))
        }
        val before = page("nine", listOf("nine", "ten", "home", "away"))
        val after = page("half nine", listOf("home", "eleven", "half nine", "ten"))
        readBack(before, after, Input.Fill(0, listOf(0, 3))) { world, name ->
            val result = assertNotNull(world.pages[0])
            assertEquals(1 to 2, result.correct to result.total, name)
            val nine = if (name == "before") "nine" else "half nine"
            val pages = if (name == "before") before.pages else after.pages
            assertEquals(listOf(nine, "away"), pages.single().words(result.signed).toList(), name)
        }
    }

    /** The marked words were corrected. The pin stays what he made, and he can still drop it. */
    @Test
    fun aMarkInARewrittenRowStaysHis() {
        val question = ask("exhibit", listOf(alpha), listOf(beta))
        val before = first(question, "alpha one", "the lamp was of")
        val after = first(question, "alpha one", "The lamp was off.")
        val row = Target.Message(thread.id, "the lamp was of")
        val marks = listOf(Phrase(row, "lamp"), Details(Phrase(row, "was of")))
        val saves = marks.map { Input.SavePin(thread.id, 2, it) }
        val inputs = saves + Input.DropPin(thread.id, 2, marks.last()) + Input.Submit(0, said("alpha one"))
        readBack(before, after, *inputs.toTypedArray()) { world, name ->
            assertEquals(3, world.threads[thread.id]?.items?.size, name)
            val pin = PlayerPin(thread.id, 2, world.episode.episode, marks.first())
            assertEquals(listOf(pin), world.inventory.playerPins.toList(), name)
        }
        val now = Vm.run(after, World.start(title, after)).world
        assertNull(Vm.apply(after, now, saves.first()).getOrNull(), "What does not stand there cannot be marked now")
    }

    @Test
    fun aPinThatNowComesByItselfIsStillHisOnce() {
        val pin = PinDef(PinId("ticket"), "Ticket", "")
        val given = { mode: GrantMode ->
            val ops = listOf(Op.Grant(pin.id, mode), Op.Ask(0))
            pack(listOf("alpha one"), ops, listOf(ask("exhibit", listOf(alpha), listOf(beta))), pins = listOf(pin))
        }
        val inputs = arrayOf(Input.PinIt(pin.id), Input.Submit(0, said("alpha one")))
        readBack(given(GrantMode.MANUAL), given(GrantMode.AUTO), *inputs) { world, name ->
            assertEquals(setOf(pin.id), world.inventory.pins.keys, name)
        }
    }
}
