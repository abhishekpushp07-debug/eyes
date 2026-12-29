package studio.engine.casefile

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import studio.engine.director.DirectorSnapshot
import studio.engine.firstRightInput
import studio.engine.sample
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.compact
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.selection
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.StoryDate
import studio.script.model.ir.Body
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

/**
 * The four days of the fixture with everything that S15 binds to them: two sealed answers and five promises. They are played
 * by hand here, because a road has to be chosen exactly. [road] says which option he takes, by the words of the question,
 * and [shown] what he holds up, one after the other, when somebody wants to see something. With [labels] he makes his cases
 * with a sentence of the script instead of papers.
 */
internal class FourDays(
    private val road: Map<String, Int> = emptyMap(),
    private val days: List<EpisodePack> = packs,
    private val shown: List<PinId> = emptyList(),
    private val labels: Boolean = false,
) {
    val title: TitlePack = plain

    fun play(
        seed: Long = 0L,
        through: Int = days.size,
    ): Season {
        var file = SaveFile(title.manifest.id, title.manifest.version)
        val evenings = mutableListOf<Evening>()
        for (episode in FIRST..through) {
            val evening = evening(days[episode.dec()], file.season.carryFor(episode), seed)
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
        if (def.tool == CaseTable.ENVELOPE) return Input.Choose(index, START)
        if (def.present == Presentation.PROOF) {
            val tried =
                step.world.pending
                    .attempt(index)
                    .pins.size
            return Input.Present(index, shown[tried])
        }
        val chosen = road.entries.firstOrNull { it.key in def.prompt }?.value ?: road[ANY].takeIf { def.isReply() }
        val option = chosen ?: START
        val table =
            def.options[option]
                .targets
                .singleOrNull()
                ?.let { step.world.lay(it) }
        return table?.takeUnless { labels }?.let { Input.Submit(index, it) } ?: Input.Choose(index, option)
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

        val packs: List<EpisodePack> by lazy {
            written.mapIndexed { index, pack ->
                val number = index.inc()
                (if (number == THIRD) pack.withLongerSentences() else pack).promising(promises.getValue(number))
            }
        }

        fun flag(name: String) = Mark.Holds(assertNotNull(FlagExpr.parse(name).getOrNull()))

        /** What each evening knows of the promises: its own with their words, and the older ones that it keeps. */
        private val promises =
            mapOf(
                FIRST to
                    listOf(
                        Threads.Promise("why", WHY, listOf(op(FIRST, WHY))),
                        Threads.Promise("list", LIST, listOf(op(FIRST, LIST))),
                        Threads.Promise("copy", COPY, listOf(op(FIRST, COPY))),
                        Threads.Promise("own", null, listOf(op(FIRST, "Not me."))),
                        Threads.Promise("silence", "I will tell nobody that you asked.", listOf(flag("QUIET"))),
                    ),
                SECOND to listOf(kept("list", op(SECOND, "Here is the list"))),
                THIRD to listOf(kept("copy", op(THIRD, "I found the copy"))),
                LAST to
                    listOf(kept("why", op(LAST, "You wanted to know")), kept("silence", op(LAST, "Nobody told you"))),
            )

        private fun kept(
            id: String,
            mark: Mark,
        ) = Threads.Promise(id, closes = listOf(mark))

        private fun EpisodePack.promising(all: List<Threads.Promise>): EpisodePack =
            with(interactions, direction + (Threads.TABLE.name to Threads.TABLE.encode(Threads(all))))

        /** What he says with his last case. Here it is longer than the label, so that nobody can mix them up. */
        fun sentence(label: String): String = "$label, and I would say it again."

        private fun EpisodePack.withLongerSentences(): EpisodePack {
            val labels = interactions.single { ONCE in it.prompt }.options.map { it.label }
            val longer =
                direction.mapValues { (_, value) ->
                    val words = labels.fold(value.toString()) { text, label -> text.replace(label, sentence(label)) }
                    Json.parseToJsonElement(words).jsonObject
                }
            return with(interactions, longer)
        }
    }
}

internal fun InteractionDef.with(options: List<OptionDef>): InteractionDef =
    InteractionDef(present, tool, resolve, prompt, anchor, options, closesAt)

internal fun OptionDef.leaving(flags: List<FlagId>): OptionDef =
    OptionDef(label, say, result, pins, targets, flags, meters, outcome, glyph)

internal fun EpisodePack.with(
    interactions: List<InteractionDef>,
    direction: Map<String, JsonObject> = this.direction,
): EpisodePack = EpisodePack(header, ops, interactions, pages, pins, places, assets, direction, infoPages, tables)

internal fun EpisodePack.on(date: StoryDate): EpisodePack {
    val header = PackHeader(header.title, header.season, header.episode, header.name, date, header.logline)
    return EpisodePack(header, ops, interactions, pages, pins, places, assets, direction, infoPages, tables)
}
