package studio.script.compiler.check

import kotlinx.serialization.json.JsonArray
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.FieldFault
import studio.script.compiler.bind.FieldSpec
import studio.script.compiler.bind.FieldSpecs
import studio.script.compiler.bind.FieldTargets
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.Overrides
import studio.script.compiler.bind.faults
import studio.script.compiler.bind.hasOrders
import studio.script.compiler.bind.invalid
import studio.script.compiler.bind.near
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Degree
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldRun
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTable
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.script.model.story.StoryLine
import studio.script.model.story.play

/** Each scene goes into the pack of its own episode, under the number of the question that plays it. */
internal fun fieldTables(
    input: SeasonInput,
    into: MadeTables,
) {
    for (episode in input.episodes) {
        val rows = episode.scenes()
        val scenes = rows.mapNotNull { row -> row.scene?.let { scene -> episode.asked(row.at)?.to(scene) } }.toMap()
        if (scenes.isNotEmpty()) into.put(episode.pack.header.episode, FieldTable.TABLE, FieldTable(scenes))
    }
}

/**
 * Whether the scenes outside are fair. The rule of the engine itself plays them here: every end has an option, every
 * option has an order, every call has its step, and nothing is only for quick eyes or for ears.
 */
internal fun fieldProblems(input: SeasonInput): List<Problem> =
    input.episodes.flatMap { episode ->
        val tree = input.tree.episodes.first { it.number == episode.pack.header.episode }
        FieldRules(episode, tree.bindings.overrides).check()
    } + input.worn()

/** The third time he does not go outside, he does the thing with the pictures again. */
private fun SeasonInput.worn(): List<Problem> =
    episodes
        .flatMap { episode -> episode.scenes().mapIndexed { row, scene -> scene.kind() to episode.sceneLine(row) } }
        .groupBy({ it.first }, { it.second })
        .filterKeys { it != null }
        .flatMap { (kind, lines) ->
            lines.withIndex().drop(OFTEN).map { (index, line) ->
                Problem(ProblemCode.BIND_FIELD_INVALID, Severity.WARNING, "This is $kind number ${index.inc()}. $WORN", line)
            }
        }

private fun FieldSpec.kind(): String? =
    when {
        watch != null -> "watch"
        walk != null -> "walk"
        raid != null -> "raid"
        else -> null
    }

private fun LoweredEpisode.sceneLine(row: Int): SourceRef = checkNotNull(tables.of(FieldSpecs.TABLE)).at("field[$row]")

private fun LoweredEpisode.scenes(): List<FieldSpec> =
    tables
        .of(FieldSpecs.TABLE)
        ?.value
        ?.field
        .orEmpty()

private fun LoweredEpisode.asked(at: StoryLine): Int? = (pack.ops[at.pc] as? Op.Ask)?.interaction

private class FieldRules(
    private val episode: LoweredEpisode,
    private val overrides: Overrides,
) {
    private val rows = episode.scenes()

    fun check(): List<Problem> {
        val played = rows.mapNotNull { episode.asked(it.at) }
        // Without a scene and without an order it is a list of answers, as every tool is that nobody has bound.
        val bare =
            episode.pack.interactions.indices
                .filter { isScene(it) && it !in played }
                .filter { episode.pack.interactions[it].hasOrders() }
        // A row that names the wrong question leaves the right one bare. Saying both would be one mistake told twice.
        val found = rows.indices.flatMap(::row)
        if (found.any { it.severity == Severity.ERROR }) return found
        return found + bare.map { broken(question(it), BARE) }
    }

    private fun isScene(question: Int) = episode.pack.interactions[question].tool == TOOL

    private fun row(index: Int): List<Problem> {
        val row = rows[index]
        val question = episode.asked(row.at)?.takeIf(::isScene)
        val scene = row.scene
        if (question == null) return listOf(fault(index, FieldFault("at", NO_SCENE)))
        if (rows.take(index).any { it.at == row.at }) return listOf(fault(index, FieldFault("at", TWICE)))
        if (scene == null) return listOf(fault(index, FieldFault("", KIND)))
        val broken = row.faults().map { fault(index, it) } + listOfNotNull(asked(row, question))
        return broken.ifEmpty { played(index, scene, question) }
    }

    private fun fault(
        row: Int,
        fault: FieldFault,
    ): Problem = broken(line(row, fault.path), fault.text)

    private fun broken(
        ref: SourceRef,
        text: String,
    ): Problem = invalid(ref, text, ProblemCode.BIND_FIELD_INVALID)

    private fun line(
        row: Int,
        path: String,
    ): SourceRef = checkNotNull(episode.tables.of(FieldSpecs.TABLE)).at("field[$row].$path".removeSuffix("."))

    /** What is wrong with the question itself. In a watch and a raid silence is an order too: nobody sent. */
    @Suppress("TitleFileWalk") // A walk on the plan, no folder.
    private fun asked(
        row: FieldSpec,
        question: Int,
    ): Problem? {
        val binding = binding(question)
        val runsOut = binding?.block?.get("deadline") != null && binding.onTimeout == null
        // As he wrote it. Until the field is on the phone the studio opens the list itself, so that nobody stands still.
        val listed = binding?.block?.let { it["optionDelayMs"] != null || it["optionPolicy"] == "always" } == true
        val text =
            when {
                episode.pack.interactions[question].resolve == Resolution.RETRY -> AGAIN
                listed -> LISTED
                row.walk != null && runsOut -> SILENT
                else -> return null
            }
        return broken(question(question), text)
    }

    private fun played(
        row: Int,
        scene: FieldScene,
        question: Int,
    ): List<Problem> {
        val tried = Tried(scene)
        val limit = Problem(ProblemCode.BIND_FIELD_INVALID, Severity.WARNING, STOPPED, line(row, ""))
        val calls = listOfNotNull(limit.takeIf { tried.stopped }) + tried.calls().map { fault(row, it) }
        val options = options(tried, question)
        val open =
            tried.ends.filterKeys { it !in options.taken }.map { (degree, order) ->
                val end = FieldTargets.written(order)
                val text = "$end ends ${degree.words()}, and no option waits for that. Give one targets = [\"$end\"]"
                fault(row, FieldFault("", text))
            }
        return calls + options.problems.ifEmpty { open }
    }

    private class Options(
        val taken: Set<Degree>,
        val problems: List<Problem>,
    )

    /** An option takes every end that one of its orders has. */
    private fun options(
        tried: Tried,
        question: Int,
    ): Options {
        val options = episode.pack.interactions[question].options
        val ends = options.map { option -> option.targets.map(tried::end) }
        val taken = ends.flatten().filterNotNull().toSet()
        val spare = tried.ends.entries.firstOrNull { it.key !in taken }
        val advice =
            if (spare == null) {
                "Every end has its option already, so take this one out."
            } else {
                "Write one that ends ${spare.key.words()}: targets = [\"${FieldTargets.written(spare.value)}\"]"
            }
        val problems =
            options.indices.mapNotNull { index ->
                val above = ends.take(index).indexOfFirst { it.any { end -> end != null && end in ends[index] } }
                val label = "\"${options[index].label}\""
                val text =
                    when {
                        ends[index].isEmpty() || null in ends[index] -> "$label has no order that this scene can play."
                        above >= FIRST -> "$label ends like \"${options[above].label}\", so nobody could ever hear it."
                        else -> return@mapNotNull null
                    }
                broken(option(question, index), "$text $advice")
            }
        return Options(taken, problems)
    }

    private fun asks(question: Int): Int = episode.pack.ops.indexOfFirst { (it as? Op.Ask)?.interaction == question }

    private fun place(question: Int): SourceRef = episode.sources.refs[asks(question)]

    private fun binding(question: Int): InteractionBinding? = overrides.choices[place(question)]

    private fun question(question: Int): SourceRef = binding(question)?.block?.ref ?: place(question)

    /** The line of its targets in the binding, or of the option, or of the question. */
    private fun option(
        question: Int,
        option: Int,
    ): SourceRef {
        val binding = binding(question) ?: return place(question)
        val story = overrides.file?.story ?: return binding.block.ref
        val label = binding.item.options[option].label
        val row = binding.block.children("option").indexOfFirst { label.startsWith(it["at"].orEmpty()) }
        val choice = (story.source.data["choice"] as? JsonArray).orEmpty().indexOf(binding.block.data)
        val path = "choice[$choice].option[$row]"
        val line = story.source.lines["$path.targets"] ?: story.source.lines[path] ?: return binding.block.ref
        return SourceRef(story.file, line)
    }
}

/** What the orders of a scene lead to, the first order for each end. */
private class Tried(
    private val scene: FieldScene,
) {
    val ends: MutableMap<Degree, Order> = sortedMapOf()
    val stopped: Boolean
    private val steps = mutableMapOf<String, FieldRun.Step>()

    init {
        val orders = scene.orders().take(MOST.inc()).toList()
        stopped = orders.size > MOST
        for (order in orders.take(MOST)) {
            val run = scene.play(order) ?: continue
            ends.putIfAbsent(run.degree, order)
            run.steps.associateByTo(steps) { it.name }
        }
    }

    fun end(target: Target): Degree? = Order.of(target)?.let(scene::play)?.degree

    /** Every call needs a step that sets it off and somebody who says it. A step may hide behind the last order tried. */
    fun calls(): List<FieldFault> =
        scene.calls.withIndex().mapNotNull { (index, call) ->
            val step = steps[call.on]
            val unit = step?.unit != null
            when {
                step == null && stopped -> null
                step == null -> FieldFault("call[$index].on", "This never happens here.${near(call.on, steps.keys)}")
                unit && call.sign != null -> FieldFault("call[$index].sign", UNIT_SAYS)
                !unit && call.sign.isNullOrBlank() -> FieldFault("call[$index]", NOBODY_SAYS)
                else -> null
            }
        }
}

/** Orders enough to meet every end and every step once. Only a raid has to try them all. */
private fun FieldScene.orders(): Sequence<Order> =
    when (val brief = brief) {
        is FieldBrief.Raid -> {
            chains(brief.units.map { unit -> listOf(null) + brief.doors.keys.map { Order.Move(it, unit.id) } })
        }

        is FieldBrief.Follow -> {
            chains(brief.corners.indices.map(::choices))
        }

        // The best picture decides, so one is enough, and an end can only begin where a window opens or closes.
        is FieldBrief.Watch -> {
            val edges = (truth as FieldTruth.Watch).windows.flatMap { listOf(it.from, it.to.inc()) }
            sequenceOf(Order(emptyList())) + edges.map { Order(listOf(Order.Move(brief.clip.value, "$it"))) }
        }
    }

/** One step for each thing that can happen at this corner. What happens there depends on nothing before it. */
private fun FieldScene.choices(corner: Int): List<Order.Move> {
    val walk = brief as FieldBrief.Follow
    val place = walk.corners[corner]
    val alone =
        copy(
            brief = walk.copy(corners = listOf(place)),
            truth = (truth as FieldTruth.Follow).let { it.copy(corners = listOf(it.corners[corner])) },
        )
    return place.ways.keys
        .flatMap { way -> listOf(true, false).map { near -> Order.Move(place.at, FieldBrief.step(way, near)) } }
        .distinctBy { move -> alone.play(Order(listOf(move)))?.steps?.map { it.name } }
}

private fun chains(places: List<List<Order.Move?>>): Sequence<Order> =
    places
        .fold(sequenceOf(emptyList<Order.Move>())) { some, moves ->
            some.flatMap { before -> moves.asSequence().map { before + listOfNotNull(it) } }
        }.map(::Order)

private fun Degree.words() = name.lowercase()

private const val TOOL = "field"
private const val FIRST = 0
private const val ONE = 1
private const val OFTEN = 2
private const val MOST = 20_000
private const val WORN = "Twice in a season is an evening he remembers, more is a habit. Ask whether the story needs it."
private const val BARE = "The tool 'field' needs a scene. Write a [[field]] with the first words of this question."
private const val NO_SCENE =
    "This is no question with the tool 'field'. Write present = \"tool\" and tool = \"field\" in its [[choice]]."
private const val TWICE = "This question has a scene already. Take one of the two out."
private const val KIND = "A scene is one of [field.watch], [field.walk] and [field.raid]. Write exactly one of them."
private const val AGAIN = "Nobody can take back an order. Write resolve = \"commit\" at this question."
private const val LISTED =
    "The list of options would name every end before he decides. Take optionDelayMs and optionPolicy out of this question."
private const val SILENT =
    "When the time is up he has gone no way at all, and no walk ends so. Write onTimeout = true at one option."
private const val STOPPED =
    "Only the first $MOST orders of this scene were tried, so an end may be without its option and a call without its step."
private const val UNIT_SAYS = "The unit that does it says this. Take the sign out."
private const val NOBODY_SAYS = "No unit does this, so write a sign: who says it?"
