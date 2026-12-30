package studio.engine.paper

import studio.engine.EngineFixture
import studio.engine.sample
import studio.engine.save.CurrentEpisode
import studio.engine.session.ReplayCodes
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.Clause
import studio.script.model.story.ClauseRule
import studio.script.model.story.Clauses
import studio.script.model.story.Statement
import studio.script.model.story.StoryLine
import kotlin.test.assertNotNull

/** An officer, a form and one question: a page without the deed is pushed back. */
internal object Desk {
    private const val ASK = 0

    /** Where the first question stands in the script. The next one stands right after it. */
    private const val ASKED = 2
    private const val EPISODE = 1
    private val cast = sample().first.cast
    val player = cast.contacts.first { it.kind == ContactKind.ME }.id
    private val officer = cast.contacts.first { it.kind != ContactKind.ME }.id
    val room = OpContext.InThread(cast.threads.first().id)

    val form =
        Statement(
            at = place(ASKED),
            kind = Statement.Kind.STATEMENT,
            clauses =
                listOf(
                    Clause("tuesday", "On Tuesday I had the key.", slot = "day", says = listOf("day")),
                    Clause("monday", "On Monday I had the key.", slot = "day", says = listOf("day")),
                    Clause("opened", "I opened the box.", says = listOf("deed")),
                    Clause("knew", "I knew it was empty."),
                ),
            rules = listOf(ClauseRule("Which day was it?", needs = "day")),
            paper = Statement.Paper(AssetId("form"), "Statement", officer),
            pen = true,
        )

    /** A line of this episode. */
    fun place(pc: Int): StoryLine = StoryLine(SeasonId("s1"), EPISODE, pc)

    /** The question of [andThen]. */
    val next: StoryLine = place(ASKED.inc())

    fun says(
        words: String,
        at: StoryInstant? = null,
    ) = Op.Say(officer, Body.Text(words), at)

    private fun target(
        vararg picked: String,
        terms: ClauseTerms = ClauseTerms(),
    ) = listOf(ClauseTarget(picked.toList(), terms))

    private val answers =
        listOf(
            OptionDef(
                "With the deed",
                targets = target("tuesday", "opened", terms = ClauseTerms(needs = listOf(listOf("opened")))),
                outcome = listOf(says("Thank you.")),
            ),
            OptionDef(
                "Without it",
                result = ChoiceResult.WRONG,
                targets = target("tuesday"),
                outcome = listOf(says("And what did you do?")),
            ),
        )

    fun episode(
        statement: Statement = form,
        options: List<OptionDef> = answers,
        at: StoryInstant? = null,
    ): EngineFixture {
        val (title, pack) = sample()
        val ask = InteractionDef(Presentation.TOOL, "statement", Resolution.RETRY, "Write it down.", null, options)
        val ops = listOf(Op.Enter(room), says("Sit down.", at), Op.Ask(ASK), says("You may go."), Op.Lock("End", true))
        val pictures = mapOf(Clauses.TABLE.name to Clauses.TABLE.encode(mapOf("first" to statement)))
        return title to EpisodePack(pack.header, ops, listOf(ask), direction = pictures)
    }

    /** A second form right after the first, and nobody says anything more. */
    fun EngineFixture.andThen(
        form: Statement,
        option: OptionDef,
    ): EngineFixture {
        val asked =
            with(
                second.interactions.single(),
            ) { InteractionDef(present, tool, resolve, prompt, anchor, listOf(option)) }
        val ops =
            second.ops.take(second.ops.indexOf(Op.Ask(ASK)).inc()) + Op.Ask(second.interactions.size) +
                second.ops.last()
        val forms = Clauses.TABLE.encode(Clauses.TABLE.of(second).orEmpty() + ("second" to form))
        val pictures = mapOf(Clauses.TABLE.name to forms)
        return first to EpisodePack(second.header, ops, second.interactions + asked, direction = pictures)
    }

    /** The machine alone, without anybody who reveals. */
    fun EngineFixture.play(vararg inputs: Input): Pair<World, Journal> {
        var world = Vm.run(second, World.start(first, second)).world
        var journal = Journal()
        for (input in inputs) {
            val step = assertNotNull(Vm.applyRecorded(second, world, input).getOrNull(), "$input")
            journal = journal.append(input, world, step)
            world = step.world
        }
        return world to journal
    }

    /** The same out of a journal, on this script or on an update of it. */
    fun EngineFixture.replay(journal: Journal): World =
        journal.inputs.fold(Vm.run(second, World.start(first, second)).world) { world, input ->
            assertNotNull(Vm.applyRecorded(second, world, input).getOrNull(), "$input").world
        }

    /** What is left of a finished episode: the codes of its result, read again. */
    fun EngineFixture.kept(played: Pair<World, Journal>): Journal {
        val (world, journal) = played
        val result = assertNotNull(world.result)
        val codes = ReplayCodes(first, second, result).record(CurrentEpisode(world.episode, "", "", journal = journal))
        return ReplayCodes(first, second, result.copy(replay = codes)).journal()
    }

    fun page(vararg picked: String) = Input.Submit(ASK, ClauseTarget(picked.toList()))
}
