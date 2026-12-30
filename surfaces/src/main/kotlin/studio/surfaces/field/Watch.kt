package studio.surfaces.field

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.engine.query.Field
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
    /** How long he has watched. The order does not know it, so the page has to keep it. */
    var elapsedMs: Long by mutableLongStateOf(elapsedMs)
        private set

    /** What is on the screen. A touch keeps exactly this. */
    val sight: FieldBrief.Sight? by derivedStateOf { line.at(this.elapsedMs) }
    val time: String by derivedStateOf { line.clock(this.elapsedMs) }

    /** The picture he wanted a second time. */
    private var again: Int? by mutableStateOf(null)

    /** Only as long as that picture stands there. Of the next one it would be a lie. */
    val twice: Boolean get() = again != null && again == sight?.frame

    /** Nothing new comes any more. */
    val over: Boolean by derivedStateOf { this.elapsedMs >= line.durationMs }

    /** The roll is full or nothing more comes. To lay the camera down is the one step that is left. */
    val ending: Boolean get() = over || roll.left <= NONE

    /** The kept picture he is looking at while the watch goes on. */
    var opened: FieldBrief.Sight? by mutableStateOf(null)
        private set
    var asking: Boolean by mutableStateOf(false)
        private set
    override var given: Order? by mutableStateOf(null)
        private set
    override val voices: Voices = Voices()
    override val left: List<Any?> get() = listOf(elapsedMs, opened?.frame, asking) + voices.left
    override val runs: Boolean get() = given == null || voices.said > NONE
    override val order: Order get() = Order(roll.kept.map { Order.Move(clip.value, it.toString()) })

    override fun goOn(left: List<Any?>) {
        (left.firstOrNull() as? Long)?.let { elapsedMs = it.coerceIn(elapsedMs, line.durationMs) }
        (left.getOrNull(PICTURE) as? Int)?.let(::open)
        ask(left.getOrNull(QUESTION) == true)
        voices.goOn(left.drop(OWN))
    }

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
        given = given ?: order
        asking = false
    }

    override fun next(run: Field.Run?) {
        if (given == null) elapsedMs = line.next(elapsedMs) else voices.next(run?.calls().orEmpty())
    }

    /** Without a clock the first call stands there by itself, for the camera is down and nothing else is left to see. */
    override suspend fun tell(
        run: Field.Run,
        speak: Speak,
        slow: Boolean,
    ) {
        if (!slow) return voices.say(run.calls(), speak)
        if (voices.said == NONE) next(run)
        voices.follow(run.calls(), speak)
    }

    /** Whoever was away has missed nothing. The watch waited for him. */
    suspend fun run() =
        whileSeen { ms ->
            if (given == null) elapsedMs = (elapsedMs + ms).coerceAtMost(line.durationMs)
            given == null && !over
        }

    companion object {
        private const val START = 0L
        private const val NONE = 0

        /** The places in what he left. */
        private const val PICTURE = 1
        private const val QUESTION = 2
        private const val OWN = 3

        fun open(
            brief: FieldBrief.Watch,
            from: StoryInstant?,
            order: Order = Order(emptyList()),
        ): Watch {
            val roll = Roll(brief.shots, order.moves.map { it.what.toInt() })
            val line = WatchLine(brief.sights, from, brief.fps)
            // After a new start only the pictures are left. Nobody sees again what was before them, with a roll to spend.
            return Watch(brief.clip, line, roll, line.since(roll.kept))
        }
    }
}
