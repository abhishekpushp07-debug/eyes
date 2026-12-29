package studio.surfaces.field

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import studio.kernel.StoryInstant
import studio.script.model.story.FieldBrief

/**
 * Without a film the stills stand on one line of time: the first is there from the beginning, each stays until the next
 * one comes, and the last one for good. The next one waits until this one has stood for four seconds, for a hand needs
 * them.
 */
@Immutable
internal class WatchLine(
    sights: List<FieldBrief.Sight>,
    private val from: StoryInstant?,
    private val fps: Int,
) {
    private val sights: PersistentList<FieldBrief.Sight> = sights.sortedBy { it.frame }.toPersistentList()

    /** When each sight comes, by its frame. */
    private val opens: PersistentMap<Int, Long> =
        buildMap {
            var free = START
            for (sight in this@WatchLine.sights) {
                val at = if (isEmpty()) START else maxOf(free, (sight.frame * SECOND + fps - ONE) / fps)
                put(sight.frame, at)
                free = at + LEAST
            }
        }.toPersistentMap()

    /** After this nothing new comes. The camera stands until he lays it down. */
    val durationMs: Long = this.sights.lastOrNull()?.let { opens.getValue(it.frame) + REST } ?: START

    /** All that was on the screen up to this moment. */
    fun seen(elapsedMs: Long): List<FieldBrief.Sight> = sights.filter { opens.getValue(it.frame) <= elapsedMs }

    fun at(elapsedMs: Long): FieldBrief.Sight? = sights.lastOrNull { opens.getValue(it.frame) <= elapsedMs }

    /** When something new comes, or when nothing new comes any more. */
    fun next(elapsedMs: Long): Long = opens.values.filter { it > elapsedMs }.minOrNull() ?: durationMs

    fun of(frame: Int): FieldBrief.Sight? = sights.firstOrNull { it.frame == frame }

    /** Whoever has kept these pictures was there when the last of them came. */
    fun since(frames: List<Int>): Long = frames.mapNotNull { opens[it] }.maxOrNull() ?: START

    /** Loaded before it is shown, so that no picture ever starts black. */
    fun after(sight: FieldBrief.Sight): FieldBrief.Sight? = sights.getOrNull(sights.indexOf(sight) + ONE)

    /** The clock of the story with its seconds, or how long he has been standing here where the story has no clock. */
    fun clock(elapsedMs: Long): String {
        val seconds = elapsedMs / SECOND
        val minutes = seconds / MINUTE
        val start = from?.plus(minutes)?.clock?.format() ?: minutes.two()
        return "$start:${(seconds % MINUTE).two()}"
    }

    fun clock(sight: FieldBrief.Sight): String = clock(opens.getValue(sight.frame))

    private fun Long.two(): String = toString().padStart(TWO, '0')

    private companion object {
        const val START = 0L
        const val LEAST = 4_000L
        const val REST = 8_000L
        const val SECOND = 1_000L
        const val MINUTE = 60L
        const val ONE = 1
        const val TWO = 2
    }
}
