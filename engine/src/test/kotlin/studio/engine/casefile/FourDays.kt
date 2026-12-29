package studio.engine.casefile

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorSnapshot
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.firstRightInput
import studio.engine.sample
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.History
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.compact
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.StoryRows
import studio.engine.vm.Vm
import studio.engine.vm.selection
import studio.engine.world.Carry
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.FlagExpr
import studio.kernel.StoryDate
import studio.script.model.ir.Body
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.pack.TitlePack
import studio.script.model.story.CaseTable
import studio.script.model.story.Mark
import studio.script.model.story.Threads
import kotlin.test.assertNotNull

private const val START = 0

/** One evening as somebody played it. [steps] has what the engine did at the start and after each input. */
internal class Evening(
    val pack: EpisodePack,
    val carry: Carry,
    val seed: Long,
    val steps: List<Step>,
    val journal: Journal,
) {
    val world: World get() = steps.last().world
}

internal class Season(
    val evenings: List<Evening>,
    val file: SaveFile,
)

/**
 * The four days of the fixture with everything that S15 binds to them: two sealed answers and four promises. They are played
 * by hand here, because a road has to be chosen exactly. [road] says which option he takes, by the words of the question.
 */
internal class FourDays(
    private val road: Map<String, Int> = emptyMap(),
) {
    val title: TitlePack = plain.copy(tables = mapOf(Threads.TABLE.name to Threads.TABLE.encode(Threads(promises))))

    fun play(
        seed: Long = 0L,
        through: Int = LAST,
    ): Season {
        var file = SaveFile(title.manifest.id, title.manifest.version)
        val evenings = mutableListOf<Evening>()
        for (episode in FIRST..through) {
            val evening = evening(packs[episode.dec()], file.season.carryFor(episode), seed)
            evenings.add(evening)
            file = file.finish(evening)
        }
        return Season(evenings, file)
    }

    private fun evening(
        pack: EpisodePack,
        carry: Carry,
        seed: Long,
    ): Evening {
        var journal = Journal()
        val steps = mutableListOf(Vm.run(pack, World.start(title, pack, carry, seed)))
        while (true) {
            val before = steps.last()
            val input = input(pack, before) ?: break
            val step = assertNotNull(Vm.apply(pack, before.world, input).getOrNull(), "$input")
            journal = journal.append(input, before.world, step)
            steps.add(step)
        }
        return Evening(pack, carry, seed, steps, journal)
    }

    private fun input(
        pack: EpisodePack,
        step: Step,
    ): Input? {
        val index = (step.block as? Block.NeedsChoice)?.interaction ?: return firstRightInput(pack, step)
        val def = pack.interactions[index]
        val chosen = road.entries.firstOrNull { it.key in def.prompt }?.value ?: road[ANY].takeIf { def.isReply() }
        val option = chosen ?: START
        val table =
            def.options[option]
                .targets
                .singleOrNull()
                ?.let { step.world.lay(it) }
        return table?.let { Input.Submit(index, it) } ?: Input.Choose(index, option)
    }

    private fun InteractionDef.isReply() = present == Presentation.REPLY

    /** The first papers in his hands that make this case, and all but one ground of it for a case that lacks one. */
    private fun World.lay(target: Target): Target? {
        if (target is Target.Against) return lay(target.target)?.let { Target.Against(target.claim, it) }
        if (target !is Grounds) return null
        val legs = target.legs.filterIndexed { index, _ -> index != target.lacking }
        val papers = legs.map { leg -> leg.items.first { it !is Target.Pin || it.id in inventory }.asLaid(this) }
        val anything = Target.Pin(inventory.pins.keys.first())
        return SetOf(papers.toSet().ifEmpty { setOf(anything) })
    }

    private fun Target.asLaid(world: World): Target =
        if (this is Target.Message) world.selection(this) ?: this else this

    private fun SaveFile.finish(evening: Evening): SaveFile {
        val world = evening.world
        val header = evening.pack.header
        val current =
            CurrentEpisode(
                world.episode,
                header.contentHash,
                header.structureHash,
                evening.carry,
                evening.seed,
                evening.journal,
                DirectorSnapshot(revealed = world.seq, ended = true),
            )
        return copy(current = current).compact(title, evening.pack, world)
    }

    companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val LAST = 4

        /** In a road: the replies that have no question of their own. */
        const val ANY = "a reply"
        const val DRAWER = "Put a name in the drawer"
        const val ONCE = "Say it once"
        const val KEY = "Who had key 3"
        private const val WHY = "I will tell you why it matters"
        private const val LIST = "I will send you the list of keys tomorrow."
        private const val COPY = "I will bring the copy, if I can find it."
        private val plain = sample("p72").first
        private val written = (FIRST..LAST).map { sample("p72", it).second }

        /** The operation that says a line, or asks a question, which begins with [words]. */
        fun op(
            episode: Int,
            words: String,
        ): Mark.Reached {
            val pack = written[episode.dec()]
            val op =
                pack.ops.indexOfFirst { op ->
                    val text = ((op as? Op.Say)?.body as? Body.Text)?.text
                    val prompt = (op as? Op.Ask)?.let { pack.interactions[it.interaction].prompt }
                    words in (text ?: prompt).orEmpty()
                }
            check(op in pack.ops.indices) { words }
            return Mark.Reached(episode, op)
        }

        val packs: List<EpisodePack> =
            written.mapIndexed { index, pack ->
                when (index.inc()) {
                    SECOND -> pack.sealing("tuesday", DRAWER, "Here is what you wrote on Tuesday.")
                    THIRD -> pack.withSentences().sealing("wednesday", ONCE, "And this is what you laid down")
                    else -> pack
                }
            }

        fun flag(name: String) = Mark.Holds(assertNotNull(FlagExpr.parse(name).getOrNull()))

        val promises =
            listOf(
                Threads.Promise("why", WHY, listOf(op(FIRST, WHY)), listOf(op(LAST, "You wanted to know"))),
                Threads.Promise("list", LIST, listOf(op(FIRST, LIST)), listOf(op(SECOND, "Here is the list"))),
                Threads.Promise("copy", COPY, listOf(op(FIRST, COPY)), listOf(op(THIRD, "I found the copy"))),
                Threads.Promise("own", null, listOf(op(FIRST, "Not me.")), emptyList()),
                Threads.Promise(
                    "silence",
                    "I will tell nobody that you asked.",
                    listOf(flag("QUIET")),
                    listOf(op(LAST, "Nobody told you")),
                ),
            )

        private fun EpisodePack.question(words: String): Int = interactions.indexOfFirst { words in it.prompt }

        private fun EpisodePack.sealing(
            id: String,
            question: String,
            opens: String,
        ): EpisodePack {
            val table = CaseTable(listOf(CaseTable.Seal(id, question(question), listOf(op(LAST, opens)))))
            return withTables(mapOf(CaseTable.TABLE.name to CaseTable.TABLE.encode(table)))
        }

        /** Until the compiler binds it: the last case takes any papers, and he chooses the sentence. */
        private fun EpisodePack.withSentences(): EpisodePack {
            val index = question(ONCE)
            val def = interactions[index]
            val options =
                def.options.mapIndexed { number, option ->
                    val target = Target.Against(ClaimId("s$number"), Grounds(emptyList()))
                    OptionDef(
                        option.label,
                        result = option.result,
                        targets = listOf(target),
                        flags = option.flags,
                        outcome = option.outcome,
                    )
                }
            val claims =
                def.options.mapIndexed { number, option ->
                    val from = "text(\"${option.label}\")"
                    JsonObject(mapOf("id" to JsonPrimitive("s$number"), "from" to JsonPrimitive(from)))
                }
            val place = "choice.${ops.indexOf(Op.Ask(index))}"
            val asked = place to JsonObject(direction[place].orEmpty() + ("claim" to JsonArray(claims)))
            val bound = interactions.map { if (it === def) def.with(options) else it }
            return with(bound, direction + asked)
        }
    }
}

internal fun InteractionDef.with(options: List<OptionDef>): InteractionDef =
    InteractionDef(present, tool, resolve, prompt, anchor, options, closesAt)

internal fun EpisodePack.with(
    interactions: List<InteractionDef>,
    direction: Map<String, JsonObject> = this.direction,
): EpisodePack = EpisodePack(header, ops, interactions, pages, pins, places, assets, direction, infoPages, tables)

internal fun EpisodePack.on(date: StoryDate): EpisodePack {
    val header = PackHeader(header.title, header.season, header.episode, header.name, date, header.logline)
    return EpisodePack(header, ops, interactions, pages, pins, places, assets, direction, infoPages, tables)
}

/** What the phone would show of [evening] after so many inputs, once row [revealed] is on the screen. */
internal fun Evening.frame(
    inputs: Int = journal.inputs.size,
    revealed: Int = steps[inputs].world.seq,
): SessionState {
    val world = steps[inputs].world
    val ended = steps[inputs].block == Block.Ended && revealed == world.seq
    val rows = steps.take(inputs.inc()).fold(StoryRows.Builder()) { rows, step -> rows.record(step) }.build()
    return SessionState(
        view = RevealedWorld(world, revealed, pack, rows),
        director = DirectorState(DirectorMode.IDLE, revealed, locked = false),
        status = if (ended) SessionStatus.EPISODE_ENDED else SessionStatus.PLAYING,
    )
}

/** Every moment of an evening: after each input, row by row. */
internal fun Evening.frames(): Sequence<SessionState> =
    sequence {
        for (inputs in steps.indices) {
            val from = if (inputs == START) START else steps[inputs.dec()].world.seq
            for (revealed in from..steps[inputs].world.seq) yield(frame(inputs, revealed))
        }
    }

/** Everything that a chapter tells. */
internal fun Chapter.page(): List<Any> = listOf(number, pack.header.date, rows, answers, flags)

/** The book at [frame], which is a moment of this season, when only the evenings before it are in the save. */
internal fun Season.book(
    frame: SessionState,
    history: History,
): Book {
    val before = file.season.results.take(frame.episode.episode.dec())
    return runBlocking { history.book(frame, SeasonState(before.toPersistentList())) }
}
