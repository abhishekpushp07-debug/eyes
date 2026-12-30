package studio.engine.vm

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentHashMapOf
import kotlinx.collections.immutable.persistentListOf
import studio.engine.world.Item
import studio.kernel.FlagId
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap

/**
 * Where each live row of one playback came from. Rebuilt from its steps, never saved. A built value never changes,
 * so a frame can keep it: [studio.engine.director.RevealedWorld] cuts every answer at what the player has seen.
 */
internal class StoryRows private constructor(
    /** By row: twice the last main operation so far, one higher when that operation wrote the row itself. */
    private val codes: IntArray,
    /** By operation: the row that came with it or first after it. Zero while it was not played. */
    private val played: IntArray,
    private val marks: Marks,
    /** Not a part of the answers: a new playback has a new one, and the empty value has none. */
    private val changed: ConcurrentMap<Item, Item>? = null,
) {
    /** One object for a changed message in all frames of a playback, as every other row has. Screens tell their rows apart by it. */
    fun same(item: Item): Item = changed?.putIfAbsent(item, item) ?: item

    /** The main operation that wrote this row. Seeds, lines of an answer and generated replies have none. */
    fun pcOf(seq: Int): Int? = code(seq)?.takeIf { it and OWN == OWN }?.shr(OWN)

    /** The last main operation with a row up to here. This is how far the script had come. */
    fun reached(seq: Int): Int? = code(seq)?.shr(OWN)?.takeIf { it >= NONE }

    /** The row that an operation came with, or the next one when it writes none. A branch not taken has no row. */
    fun playedAt(pc: Int): Int? = played.getOrNull(pc)?.takeIf { it > NONE }

    fun answerOf(seq: Int): Input.Choose? = marks.answers[seq]

    /** The last row before this playback set the flag. */
    fun setAt(flag: FlagId): Int? = marks.flags[flag]

    fun pills(kind: String): PersistentList<Item.Pill> = marks.pills[kind] ?: persistentListOf()

    private fun code(seq: Int): Int? = codes.getOrNull(seq.dec())

    private data class Marks(
        val answers: PersistentMap<Int, Input.Choose> = persistentHashMapOf(),
        val flags: PersistentMap<FlagId, Int> = persistentHashMapOf(),
        val pills: PersistentMap<String, PersistentList<Item.Pill>> = persistentHashMapOf(),
    )

    class Builder(
        from: StoryRows = EMPTY,
    ) {
        // The first new row copies this array, so the source keeps its own.
        private var codes = from.codes
        private var size = codes.size
        private var played = from.played.copyOf()
        private var marks = from.marks
        private val changed = from.changed ?: ConcurrentHashMap()

        fun record(step: Step): Builder {
            val visited = step.visited.iterator()
            for (event in step.emits) {
                if (event is Emit.FlagSet) flag(event.flag)
                if (event !is Emit.ItemAdded) continue
                while (event.pc != null && playedAt(event.pc) == NONE && visited.hasNext()) play(visited.next())
                row(event.item, event.pc, event.answer)
            }
            visited.forEach(::play)
            return this
        }

        fun play(pc: Int) {
            if (pc >= played.size) played = played.copyOf(pc + pc + ROOM)
            if (played[pc] == NONE) played[pc] = size.inc()
        }

        fun row(
            item: Item,
            pc: Int?,
            answer: Input.Choose? = null,
        ) {
            val before = if (size == NONE) NOWHERE else codes[size.dec()]
            if (size == codes.size) codes = codes.copyOf(size + size + ROOM)
            codes[size++] = if (pc == null) before and OWN.inv() else pc + pc + OWN
            if (answer != null) marks = marks.copy(answers = marks.answers.putting(size, answer))
            if (item is Item.Pill) {
                val same = marks.pills[item.event.kind] ?: persistentListOf()
                marks = marks.copy(pills = marks.pills.putting(item.event.kind, same.adding(item)))
            }
        }

        fun flag(id: FlagId) {
            marks = marks.copy(flags = marks.flags.putting(id, size))
        }

        fun build(): StoryRows = StoryRows(codes.copyOf(size), played.copyOf(), marks, changed)

        private fun playedAt(pc: Int): Int = played.getOrElse(pc) { NONE }
    }

    companion object {
        private const val NONE = 0
        private const val OWN = 1
        private const val NOWHERE = -2
        private const val ROOM = 16
        val EMPTY = StoryRows(IntArray(NONE), IntArray(NONE), Marks())
    }
}
