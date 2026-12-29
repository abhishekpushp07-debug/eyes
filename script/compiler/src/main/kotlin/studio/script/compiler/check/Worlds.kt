package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.ThreadId
import studio.script.model.ir.Op
import studio.script.model.story.WatchRule
import java.util.SortedSet

/** The answer of [Worlds]. [met] says that the two lines stand together in one world at all. */
internal class Verdict(
    val reach: Reach,
    val met: Boolean,
)

/**
 * Asks about one window instead of a person: could the player notice it before that line? Only the worlds in which it
 * stands open at that line count. Each line of [signs] names the windows it can show, and what is spoken aloud shows all.
 */
internal class Watched(
    val rule: String,
    val signs: Map<Speech, Set<String>>,
) {
    val rules: Set<String> = signs.values.flatten().toSet() + rule
}

/**
 * Plays the season in every way that matters for one question: has [person] had one of [lines] when [by] is played?
 * It touches only the ops that carry the lines, turn a door they pass or set a flag that one of those waits for.
 */
internal class Worlds(
    private val talk: Talk,
    private val lines: Collection<Speech>,
    private val person: ContactId,
    private val by: Moment,
    private val watched: Watched? = null,
) {
    /** One way to have come this far. A flag that nobody asks for any more is forgotten, so equal worlds fall together. */
    @Suppress("LongParameterList") // The whole state of the walk.
    private data class World(
        val flags: Set<FlagId> = emptySet(),
        val open: Set<Door> = emptySet(),
        /** Conversations in which the words stand and wait for him, or a sign of one window for the player. */
        val unread: Set<Pair<ThreadId, String?>> = emptySet(),
        val met: Boolean = false,
        val knows: Boolean = false,
        /** The end of a branch that is not taken. */
        val skip: Int = 0,
        /** Questions the player has not answered yet. */
        val asked: Set<Int> = emptySet(),
    )

    private val threads = lines.mapNotNullTo(mutableSetOf()) { it.thread }
    private val rules =
        talk.chapters.associate { chapter ->
            chapter.number to
                chapter.rules.values.filter { rule ->
                    if (watched != null) rule.id in watched.rules else rule.isHis()
                }
        }
    private val doors =
        threads.filter { watched == null }.map { Door.Seat(it, person) } +
            rules.values
                .flatten()
                .map { Door.Window(it.id) }
                .distinct()
    private val turns = doors.flatMap { talk.turns[it].orEmpty() }.groupBy { it.at.op }
    private val spoken = lines.groupBy { it.at?.op }

    /** An answer may come long after its question, but not after the episode. */
    private val end = if (by.option == null) by.op else talk.chapter(by.op).ops.last

    /** The flags by which a world is named. */
    private val names: Set<FlagId> =
        buildSet {
            val scenes = (spoken.keys + by.op).filterNotNull()
            scenes
                .flatMap {
                    talk
                        .step(it)
                        .question
                        ?.options
                        .orEmpty()
                }.forEach { addAll(it.flags) }
            (turns.keys + by.op + scenes).flatMap { talk.given(Moment(it)) }.forEach { add(it.flag) }
            rules.values.flatten().forEach { addAll(it.given?.flags.orEmpty()) }
        }.filterTo(mutableSetOf()) { flag -> talk.setters[flag].orEmpty().any { it <= end } }

    /** Every flag that matters, and the last op that asks for it. */
    private val flags = names.associateWithTo(mutableMapOf()) { Int.MAX_VALUE }
    private val ops: SortedSet<Int> = sortedSetOf()
    private val good = mutableSetOf<Set<FlagId>>()
    private val bad = mutableSetOf<Set<FlagId>>()
    private var met = false

    fun verdict(): Verdict {
        names.forEach(::follow)
        (turns.keys + spoken.keys.filterNotNull() + by.op).forEach(::visit)
        var worlds = setOf(beginning())
        for (op in ops) {
            worlds = worlds.flatMap { it.late(op) }.flatMapTo(mutableSetOf()) { it.play(op) }
            if (flags.values.any { it == op }) worlds = worlds.mapTo(mutableSetOf()) { it.forget(op) }
            // Too many worlds to tell them apart. A check that cannot be sure does not accuse.
            if (worlds.size > LIMIT) return Verdict(Reach.Yes, met = true)
        }
        worlds.forEach { it.late(end) }
        return Verdict(reach(), met)
    }

    /** Words of an old conversation are known to everybody who sat in it. */
    private fun beginning(): World {
        val seated = World(open = doors.filterTo(mutableSetOf()) { it in talk.seated })
        return spoken[null].orEmpty().fold(seated) { world, line -> world.hear(line, by.op) }
    }

    /** This op matters, and so does whatever the branch around it waits for. */
    private fun visit(op: Int) {
        if (op > end || !ops.add(op)) return
        val step = talk.step(op)
        for (flag in (step.op as? Op.JumpUnless)?.expr?.flags.orEmpty()) {
            val last = flags[flag]
            flags[flag] = maxOf(last ?: op, op)
            if (last == null) follow(flag)
        }
        step.block?.let(::visit)
    }

    private fun WatchRule.isHis() = reader == person && threads.any { it in this@Worlds.threads }

    private fun follow(flag: FlagId) = talk.setters[flag].orEmpty().forEach(::visit)

    private fun World.forget(op: Int): World = copy(flags = flags.filterTo(mutableSetOf()) { isAsked(it, op) })

    private fun isAsked(
        flag: FlagId,
        after: Int,
    ): Boolean = flags.getValue(flag) > after

    private fun World.play(op: Int): List<World> {
        val carried = turns[op].orEmpty().filter { it.carried }.fold(this) { world, turn -> world.turn(turn) }
        if (op < skip) return listOf(carried)
        val step = talk.step(op)
        val told = carried.copy(skip = NO_BRANCH).tell(op, null)
        if (step.op is Op.JumpUnless && !step.op.expr.holds(told.flags)) {
            return listOf(told.copy(skip = talk.chapter(op).ops.first + step.op.to))
        }
        val question = step.question ?: return listOf(told)
        return told.copy(asked = asked + op).answers(setOf(op)).flatMap { world ->
            val stays = world.takeIf { op !in it.asked || question.waits }
            val passes = world.copy(asked = world.asked - op).takeIf { question.patient || step.lapses }
            listOfNotNull(stays, passes)
        }
    }

    /** Answers that come only now, to questions that were left open. */
    private fun World.late(op: Int): List<World> =
        answers(asked).map { world -> world.copy(asked = world.asked.filterTo(mutableSetOf()) { closes(it) > op }) }

    private fun closes(op: Int): Int {
        val ops = talk.chapter(op).ops
        return talk
            .step(op)
            .question
            ?.closesAt
            ?.plus(ops.first) ?: ops.last.inc()
    }

    /** This world and every other that the player can make of it by answering these questions, wrong answers included. */
    private fun World.answers(questions: Set<Int>): Set<World> {
        val all = mutableSetOf(this)
        val open = ArrayDeque(all)
        while (open.isNotEmpty()) {
            val world = open.removeFirst()
            for (op in world.asked intersect questions) {
                val options =
                    talk
                        .step(op)
                        .question
                        ?.options
                        .orEmpty()
                options.indices.map { world.answer(op, it) }.filterTo(open, all::add)
            }
        }
        return all
    }

    private fun World.answer(
        op: Int,
        option: Int,
    ): World {
        val question = talk.step(op).question ?: return this
        val set = flags + question.sets(option).filter { it in this@Worlds.flags }
        return copy(flags = set, asked = if (question.settles(option)) asked - op else asked).tell(op, option)
    }

    /** Doors turn before the words of the same op, and he speaks before he hears what comes with it. */
    private fun World.tell(
        op: Int,
        option: Int?,
    ): World {
        val turning = turns[op].orEmpty().filter { it.at.option == option && !it.carried }.groupBy { it.at.part }
        val words = spoken[op].orEmpty().filter { it.at?.option == option }.groupBy { it.at?.part }
        val speaks = by.takeIf { it.op == op && it.option == option }?.part
        val parts = (turning.keys + words.keys + speaks).filterNotNull().sorted()
        return parts.fold(look(op)) { world, part ->
            val turned = turning[part].orEmpty().fold(world) { one, turn -> one.turn(turn) }.look(op)
            if (part == speaks && turned.counts(op)) note(turned)
            words[part].orEmpty().fold(turned) { one, line -> one.hear(line, op) }.look(op)
        }
    }

    private fun World.counts(op: Int) = watched == null || knows || windows(op).any { it.id == watched.rule }

    private fun note(world: World) {
        met = met || world.met
        (if (world.knows) good else bad).add(world.flags intersect names)
    }

    private fun World.turn(turn: DoorTurn): World =
        if (knows) this else copy(open = if (turn.opens) open + turn.door else open - turn.door)

    private fun World.hear(
        line: Speech,
        op: Int,
    ): World {
        if (watched != null && line.thread != null) return next(line, line.thread, op, watched)
        val hears =
            person == line.from || person == talk.player ||
                if (line.thread == null) line.near == null || person in line.near else reads(line.thread, op)
        if (hears) return knowing()
        return copy(met = true, unread = unread + setOfNotNull(line.thread?.to(null)))
    }

    /** The next thing in a chat takes the sign away. It was there to see if the window has stood open until then. */
    private fun World.next(
        line: Speech,
        thread: ThreadId,
        op: Int,
        watched: Watched,
    ): World {
        val open = windows(op).map { it.id }
        val past = rules[talk.chapter(op).number].orEmpty().filter { it.past }.map { it.id }
        if (open.any { thread to it in unread }) return knowing()
        val shown = watched.signs[line].orEmpty().filter { it in open || it in past }
        return copy(unread = unread.filterTo(mutableSetOf()) { it.first != thread } + shown.map { thread to it })
    }

    private fun World.knowing() = copy(open = emptySet(), unread = emptySet(), met = true, knows = true)

    private fun World.reads(
        thread: ThreadId,
        op: Int,
    ): Boolean = Door.Seat(thread, person) in open || windows(op).any { thread in it.threads }

    /** Through an open window he may scroll up to what he has missed. */
    private fun World.look(op: Int): World {
        val sees =
            watched == null && unread.isNotEmpty() &&
                windows(op).any { rule -> rule.past && rule.threads.any { it to null in unread } }
        return if (sees) knowing() else this
    }

    private fun World.windows(op: Int): List<WatchRule> =
        rules[talk.chapter(op).number].orEmpty().filter {
            Door.Window(it.id) in open && it.given?.holds(flags) != false
        }

    private fun reach(): Reach =
        when {
            bad.isEmpty() -> Reach.Yes
            good.isEmpty() -> Reach.No
            else -> Reach.Unless(bad.mapNotNull(::name).minByOrNull { it.size }?.let { FlagExpr(it) })
        }

    /** The fewest flags of this world that no good one has. */
    private fun name(world: Set<FlagId>): Set<FlagExpr.Term>? {
        val all = names.mapTo(mutableSetOf()) { FlagExpr.Term(it, negated = it !in world) }
        if (good.any(all::holdIn)) return null
        return all.fold(all.toSet()) { left, term -> (left - term).takeIf { less -> good.none(less::holdIn) } ?: left }
    }

    private companion object {
        const val NO_BRANCH = 0
        const val LIMIT = 20_000
    }
}

private fun Set<FlagExpr.Term>.holdIn(flags: Set<FlagId>): Boolean = all { (it.flag in flags) != it.negated }
