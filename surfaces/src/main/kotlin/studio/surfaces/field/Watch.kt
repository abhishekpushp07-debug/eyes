package studio.surfaces.field

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.script.model.story.FieldBrief
import studio.script.model.story.Order

/** One watch: the picture in the frame, the roll, and whether the camera still stands. */
@Stable
internal class Watch(
    private val clip: AssetId,
    val line: WatchLine,
    val roll: Roll,
    elapsedMs: Long = START,
) : FieldPlay {
    private var elapsedMs by mutableLongStateOf(elapsedMs)

    /** What is on the screen. A touch keeps exactly this. */
    val sight: FieldBrief.Sight? by derivedStateOf { line.at(this.elapsedMs) }
    val time: String by derivedStateOf { line.clock(this.elapsedMs) }

    /** The picture he wanted a second time. */
    private var again: Int? by mutableStateOf(null)

    /** Only as long as that picture stands there. Of the next one it would be a lie. */
    val twice: Boolean get() = again != null && again == sight?.frame

    /** Nothing new comes any more. */
    val over: Boolean by derivedStateOf { this.elapsedMs >= line.durationMs }

    /** The kept picture he is looking at while the watch goes on. */
    var opened: FieldBrief.Sight? by mutableStateOf(null)
        private set
    var asking: Boolean by mutableStateOf(false)
        private set
    override var given: Order? by mutableStateOf(null)
        private set

    /** Null when there is nothing to keep, or no camera any more. */
    fun press(): Roll.Reply? {
        val frame = sight?.takeIf { given == null }?.frame ?: return null
        return roll.keep(frame).also { reply -> again = frame.takeIf { reply == Roll.Reply.TWICE } }
    }

    fun open(frame: Int) {
        opened = line.of(frame).takeIf { it != opened && frame in roll.kept }
    }

    fun close() {
        opened = null
    }

    fun ask(open: Boolean) {
        asking = open && given == null
    }

    /** The camera is down and what is on the roll counts. */
    override fun give() {
        given = given ?: Order(roll.kept.map { Order.Move(clip.value, it.toString()) })
        asking = false
    }

    override fun saved(): List<String> = listOf(elapsedMs.toString()) + roll.kept.map(Int::toString)

    /** A phone that was away gives back one long step. The watch waited for him. */
    suspend fun run() {
        var last = withFrameMillis { it }
        while (given == null && elapsedMs < line.durationMs) {
            withFrameMillis { now ->
                elapsedMs = (elapsedMs + (now - last).coerceAtMost(LONGEST)).coerceAtMost(line.durationMs)
                last = now
            }
        }
    }

    companion object {
        private const val START = 0L
        private const val ONE = 1
        private const val LONGEST = 100L

        fun open(
            brief: FieldBrief.Watch,
            from: StoryInstant?,
            saved: List<String> = emptyList(),
        ): Watch {
            val elapsed = saved.firstOrNull()?.toLong() ?: START
            return Watch(
                brief.clip,
                WatchLine(brief.sights, from, brief.fps),
                Roll(brief.shots, saved.drop(ONE).map(String::toInt)),
                elapsed,
            )
        }
    }
}
