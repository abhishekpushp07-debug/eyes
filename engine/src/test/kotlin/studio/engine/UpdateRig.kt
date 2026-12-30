package studio.engine

import kotlinx.serialization.json.Json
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
import studio.engine.world.World
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.CanonicalJson
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PageDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** One question on a script and on an update of it. */
@Suppress("MagicNumber")
internal abstract class UpdateRig {
    private val fixture = sample()
    protected val title = fixture.first
    protected val thread = title.cast.threads.first()
    protected val alpha = said("alpha")
    protected val beta = said("beta")

    private val at = StoryInstant(fixture.second.header.date, StoryClock(600))

    protected fun said(words: String) = Target.Message(thread.id, words)

    /** The first line of a [pack] is row 1. */
    protected fun row(
        words: String,
        seq: Int,
    ) = Target.Message(thread.id, words, seq)

    protected fun first(
        interaction: InteractionDef,
        vararg lines: String = arrayOf("alpha one", "beta two"),
    ) = pack(lines.toList(), listOf(Op.Ask(0)), listOf(interaction))

    protected fun pack(
        lines: List<String>,
        ops: List<Op>,
        questions: List<InteractionDef> = emptyList(),
        pages: List<PageDef> = emptyList(),
        pins: List<PinDef> = emptyList(),
    ): EpisodePack {
        val said = lines.map { Op.Say(thread.members.last(), Body.Text(it), at) }
        val all = listOf(Op.Enter(OpContext.InThread(thread.id))) + said + ops + Op.Lock("End", true)
        return EpisodePack(fixture.second.header, all, questions, pages, pins).withHashes()
    }

    protected fun ask(
        tool: String,
        vararg options: List<Target>,
    ): InteractionDef {
        val answers = options.mapIndexed { number, targets -> OptionDef("Option $number", targets = targets) }
        return InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Which?", null, answers)
    }

    protected fun play(
        pack: EpisodePack,
        vararg inputs: Input,
        title: TitlePack = this.title,
    ): Pair<World, Journal> {
        var world = Vm.run(pack, World.start(title, pack)).world
        var journal = Journal()
        for (input in inputs) {
            val step = assertNotNull(Vm.apply(pack, world, input).getOrNull(), "$input")
            journal = journal.append(input, world, step)
            world = step.world
        }
        return world to journal
    }

    /** Both ways back give the same evening. The caller says what must be true of it. Returns the save. */
    protected fun readBack(
        before: EpisodePack,
        after: EpisodePack,
        vararg inputs: Input,
        titles: Pair<TitlePack, TitlePack> = title to title,
        holds: (World, String) -> Unit,
    ): String {
        assertEquals(before.header.structureHash, after.header.structureHash)
        val (then, now) = titles
        val (world, journal) = play(before, *inputs, title = then)
        holds(world, "before")
        val saved = CanonicalJson.encode(SavedJournal, journal).decodeToString()
        val running = Replayer.replay(after, World.start(now, after), Json.decodeFromString(SavedJournal, saved))
        holds(assertIs<ReplayResult.Finished>(running, "$running").step.world, "running")
        val result = assertNotNull(world.result)
        val codes = ReplayCodes(then, before, result).record(CurrentEpisode(world.episode, "", "", journal = journal))
        val read = assertNotNull(ReplayCodes(now, after, result.copy(replay = codes)).journalOrNull())
        holds(assertNotNull(Replayer.history(after, World.start(now, after), read)), "finished")
        return saved
    }

    protected fun assertOption(
        expected: Int,
        given: Target,
        before: EpisodePack,
        after: EpisodePack,
    ) = readBack(before, after, Input.Submit(0, given)) { world, name ->
        assertEquals(expected, world.pending.attempt(0).settled, "$name $given")
    }
}
