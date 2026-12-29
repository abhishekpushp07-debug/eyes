package studio.surfaces.field

import androidx.compose.runtime.Stable
import androidx.compose.runtime.saveable.Saver
import studio.engine.query.Field
import studio.script.model.story.Order

/** A scene he is in the middle of: a watch, a walk or a plan. */
@Stable
internal sealed interface FieldPlay {
    /** What he has decided so far. The session keeps it after every step, and gives it back after a new start. */
    val order: Order

    /** The order as he gave it. From then on nothing can be changed. */
    val given: Order?

    val voices: Voices

    fun give()

    /** Whether all that the order sets off was seen and heard. */
    fun over(run: Field.Run): Boolean = given != null && voices.heard >= run.calls().size

    /** A raid is played out. A walk and a watch are already behind him, and only the calls are left to hear. */
    suspend fun tell(
        run: Field.Run,
        speak: Speak,
    ) = voices.say(run.calls(), speak)
}

/**
 * Keeps the open scene of one session. The page goes when he looks into a chat or the settings: that costs him no
 * picture and no second, and it gives him none back. The phone keeps one of these as long as it keeps the session.
 */
@Stable
public class FieldMemory {
    private var place: Any? = null
    private var play: FieldPlay? = null

    internal operator fun get(place: Any): FieldPlay? = play.takeIf { this.place == place }

    internal operator fun set(
        place: Any,
        play: FieldPlay,
    ) {
        this.place = place
        this.play = play
    }
}

/** The order comes back from the session. Only the time he has watched lies here. */
internal fun fieldSaver(open: (Long) -> FieldPlay): Saver<FieldPlay, Any> =
    Saver({ play -> (play as? Watch)?.elapsedMs ?: START }, { open(it as Long) })

private const val START = 0L
