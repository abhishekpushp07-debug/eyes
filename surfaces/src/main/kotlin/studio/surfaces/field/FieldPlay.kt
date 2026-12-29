package studio.surfaces.field

import androidx.compose.runtime.Stable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import studio.script.model.story.Order

/** A scene he is in the middle of: a watch, a walk or a plan. */
@Stable
internal sealed interface FieldPlay {
    /** The order as he gave it. From then on nothing can be changed. */
    val given: Order?

    fun give()

    /** All that is needed to go on from here. */
    fun saved(): List<String>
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

/** The same through a new start of the app, as far as the system gives it back. */
internal fun fieldSaver(open: (List<String>) -> FieldPlay): Saver<FieldPlay, Any> =
    listSaver(
        { play -> listOf((play.given != null).toString()) + play.saved() },
        { words -> open(words.drop(FLAG)).also { if (words.first().toBoolean()) it.give() } },
    )

internal fun Order.words(): List<String> = moves.flatMap { listOf(it.at, it.what) }

internal fun List<String>.order(): Order = Order(chunked(PAIR) { (at, what) -> Order.Move(at, what) })

private const val FLAG = 1
private const val PAIR = 2
