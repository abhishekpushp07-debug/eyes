package studio.script.compiler.check

import kotlinx.serialization.json.JsonObject
import studio.kernel.ContactId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.blocks
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.PhoneCast
import studio.script.compiler.resolve.SeasonTree
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.StoryNote
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.groupContact
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.WatchTable

/** Reads the season once into a [Talk]. It decides nothing. */
internal class TalkReader(
    private val cast: Cast,
    private val season: SeasonTree,
    private val watch: Map<Int, WatchTable>,
    private val phones: PhoneCast? = null,
) {
    /** A line and the conversation it stands in, if it stands in one. */
    private class Place(
        val ref: SourceRef,
        val thread: ThreadId?,
        val near: Set<ContactId>?,
        val holder: ContactId?,
    )

    private val faces = Faces(cast)
    private val player = cast.contacts.find { it.kind == ContactKind.ME }?.id
    private val people = cast.threads.associateTo(mutableMapOf()) { it.id to it.members.toMutableSet() }
    private val groups = cast.threads.filter { it.kind == ThreadKind.GROUP }.mapTo(mutableSetOf()) { it.id }
    private val options =
        season.episodes
            .flatMap { it.ast?.items.orEmpty() }
            .filterIsInstance<Item.Choice>()
            .associate { choice -> choice.ref to choice.options.map { it.ref } }
    private val steps = mutableListOf<Step>()
    private val chapters = mutableListOf<Chapter>()
    private val lines = mutableMapOf<SourceRef, Moment>()
    private val speeches = mutableListOf<Speech>()
    private val turns = mutableListOf<DoorTurn>()
    private val answers = mutableMapOf<SourceRef, MutableList<Speech>>()
    private val wakes = mutableMapOf<Door.Seat, MutableList<Moment>>()

    /** The messages of which the writer says that nobody has opened them. */
    private val delivered =
        season.episodes
            .flatMap { it.story.notes<StoryNote.Ticks>() }
            .filter { it.words.substringAfterLast(' ').lowercase() in unopened }
            .mapNotNullTo(mutableSetOf()) { it.item }

    fun read(episodes: List<LoweredEpisode>): Talk {
        season.episodes.flatMap { it.ast?.items.orEmpty() }.forEach(::archive)
        episodes.sortedBy { it.pack.header.episode }.forEach(::episode)
        val doors = turns.groupBy { it.door }.mapValues { (_, all) -> all.sortedBy { it.at } }
        val seats = people.flatMapTo(mutableSetOf()) { (thread, all) -> all.map { Door.Seat(thread, it) } }
        return Talk(
            player,
            chapters,
            speeches,
            seats + doors.keys.filterIsInstance<Door.Seat>(),
            doors,
            wakes.mapValues { (_, all) -> all.sorted() },
            steps,
            lines,
            answers,
        )
    }

    /** Lines of an old conversation make no op. */
    private fun archive(item: Item) {
        val thread = (season.resolved.contexts[item.ref] as? Context.InThread)?.id
        if (item !is Item.Message || season.resolved.threads.threads[thread]
                ?.kind != ThreadKind.ARCHIVE
        ) {
            return
        }
        speeches.add(Speech(item.ref, null, season.resolved.speakers[item.ref], thread, null, listOf(item.text)))
    }

    private fun episode(lowered: LoweredEpisode) {
        val pack = lowered.pack
        val base = steps.size
        val rules = watch[pack.header.episode]?.rules.orEmpty()
        val chapter = Chapter(pack.header.episode, base until base + pack.ops.size, rules.associateBy { it.id })
        windows(chapter)
        chapters.add(chapter)
        val blocks = pack.ops.blocks()
        val halls = Halls(faces, pack, blocks)
        val story = season.episodes.first { it.number == pack.header.episode }.story
        for ((pc, op) in pack.ops.withIndex()) {
            val question = (op as? Op.Ask)?.let { pack.interactions[it.interaction] }
            steps.add(Step(op, blocks[pc]?.plus(base), question, lapses(pack.direction["choice.$pc"])))
            if (op is Op.Enter) continue
            val ref = lowered.sources.refs[pc]
            val thread = (halls.contexts[pc] as? OpContext.InThread)?.id
            val holder = phones?.turnAt(story, ref.line)?.holder
            line(Moment(base + pc), Place(ref, thread, halls.near(pc, null), holder), listOf(op))
            question?.options?.forEachIndexed { index, option ->
                val own = options[ref]?.getOrNull(index) ?: ref
                val place = Place(own, thread, halls.near(pc, index), holder)
                line(Moment(base + pc, index), place, option.outcome)
                if (question.settles(index)) {
                    answers.getOrPut(ref) { mutableListOf() }.add(place.silent(Moment(base + pc, index, AT_ONCE)))
                }
            }
        }
    }

    private fun Place.silent(at: Moment) =
        Speech(ref, at, player, thread, near.takeIf { thread == null }, emptyList(), holder = holder)

    private fun line(
        at: Moment,
        place: Place,
        ops: List<Op>,
    ) {
        lines.putIfAbsent(place.ref, at)
        ops.forEachIndexed { part, op -> hear(op, at.copy(part = part), place) }
    }

    private fun hear(
        op: Op,
        at: Moment,
        place: Place,
    ) {
        when (op) {
            is Op.Say -> {
                place.thread?.let { people.getOrPut(it) { mutableSetOf() }.add(op.from) }
                val near = place.near.takeIf { place.thread == null }
                speeches.add(
                    Speech(
                        place.ref,
                        at,
                        op.from,
                        place.thread,
                        near,
                        op.body.words,
                        place.ref in delivered,
                        place.holder,
                    ),
                )
                place.thread?.let { wakes.getOrPut(Door.Seat(it, op.from)) { mutableListOf() }.add(at) }
            }

            is Op.Narrate, is Op.Scene -> {
                val said = faces.spoken(op.told).groupBy({ it.first }, { it.second })
                said.mapTo(speeches) { (from, words) -> Speech(place.ref, at, from, null, place.near, words) }
                // A gesture beside the words of an option is no way to hear them.
                if (said.isEmpty() && at.option == null) {
                    speeches.add(Speech(place.ref, at, null, null, place.near, emptyList()))
                }
            }

            is Op.Sys -> {
                turn(op.event, at, place.thread)
            }

            else -> {}
        }
    }

    /** The table of an episode says how each window stands when it begins. */
    private fun windows(chapter: Chapter) {
        val start = Moment(chapter.ops.first)
        val before =
            chapters
                .lastOrNull()
                ?.rules
                .orEmpty()
                .keys
        (before - chapter.rules.keys).mapTo(turns) { DoorTurn(start, Door.Window(it), opens = false, carried = true) }
        for (rule in chapter.rules.values) {
            val door = Door.Window(rule.id)
            turns.add(DoorTurn(start, door, rule.from == BEFORE_EPISODE, carried = true))
            if (rule.from != BEFORE_EPISODE) turns.add(DoorTurn(Moment(start.op + rule.from), door, opens = true))
            rule.until?.let { turns.add(DoorTurn(Moment(start.op + it), door, opens = false)) }
        }
    }

    private fun turn(
        event: SysEvent,
        at: Moment,
        thread: ThreadId?,
    ) {
        val fields = event.fields
        wake(event, at, thread)
        fields["rule"]?.let { rule -> windowTurns[event.kind]?.let { turns.add(DoorTurn(at, Door.Window(rule), it)) } }
        val opens = groupTurns[event.kind]
        if (opens == null || thread == null || thread !in groups) return
        val one = fields["target"] ?: fields["who"] ?: fields["member"] ?: fields["contact"]
        val named =
            (
                fields["members"]
                    ?.split(
                        ',',
                    ).orEmpty() + listOfNotNull(one)
            ).mapNotNull { cast.groupContact(it)?.id }
        // A founding also puts everybody out who is not named.
        if (event.kind == EventKinds.GROUP_CREATED) {
            (people[thread].orEmpty() - named.toSet()).mapTo(
                turns,
            ) { DoorTurn(at, Door.Seat(thread, it), opens = false) }
        }
        named.mapTo(turns) { DoorTurn(at, Door.Seat(thread, it), opens) }
    }

    /** Whoever comes online or types in a conversation has it before him. */
    private fun wake(
        event: SysEvent,
        at: Moment,
        thread: ThreadId?,
    ) {
        if (thread == null || event.kind !in seen) return
        val person = event.fields["who"]?.let { cast.groupContact(it)?.id } ?: return
        wakes.getOrPut(Door.Seat(thread, person)) { mutableListOf() }.add(at)
    }

    private companion object {
        /** The answer itself, before its first word. */
        const val AT_ONCE = -1

        /** How a note about the ticks of a message ends when they are not blue. Any other words are for a person. */
        val unopened = setOf("one", "two", "sent", "delivered")
        val seen = setOf(EventKinds.PRESENCE_ONLINE, EventKinds.TYPING_START)
        val windowTurns = mapOf("watch.opened" to true, "watch.closed" to false)
        val groupTurns =
            mapOf(
                EventKinds.GROUP_CREATED to true,
                EventKinds.GROUP_ADDED to true,
                EventKinds.GROUP_JOINED to true,
                EventKinds.GROUP_REMOVED to false,
                EventKinds.GROUP_LEFT to false,
            )
    }
}

/** A deadline without an answer of its own lets the question pass. */
private fun lapses(direction: JsonObject?): Boolean =
    direction != null && "deadline" in direction && "onTimeout" !in direction

private val Body.words: List<String>
    get() =
        when (this) {
            is Body.Text -> listOf(text)
            is Body.Media -> listOfNotNull(caption, transcript)
            is Body.Forward -> listOf(what)
            is Body.Doc -> listOf(name)
        }
