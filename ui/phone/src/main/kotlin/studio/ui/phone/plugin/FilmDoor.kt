package studio.ui.phone.plugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import studio.kernel.ThreadId

/**
 * The films that messages brought, for a conversation that sees neither the player nor the film. It names the message,
 * and nothing is given out before that message has come.
 */
@Stable
public interface FilmDoor {
    /** The message whose film lies open over its conversation. Kept with his places, so an ended phone opens it again. */
    public var open: OpenFilm?

    /** Width over height of the film. Null: this message brought none that can be shown. */
    public fun shape(
        thread: ThreadId,
        seq: Int,
    ): Float?

    /** Its first picture, a play sign and its length. Nothing in it moves, and a touch belongs to whoever draws it. */
    @Composable
    @Suppress("ktlint:standard:function-naming") // Row is the public Compose contract.
    public fun Row(
        thread: ThreadId,
        seq: Int,
        modifier: Modifier,
    )

    /** The whole page, where he left it. One he has not begun runs by itself if he has [asked] for it just now. */
    @Composable
    @Suppress("ktlint:standard:function-naming") // Page is the public Compose contract.
    public fun Page(
        thread: ThreadId,
        seq: Int,
        asked: Boolean,
        modifier: Modifier,
    )
}

/** The film that the message [seq] brought. */
public data class OpenFilm(
    val thread: ThreadId,
    val seq: Int,
)

/** Hosts that can open a film include this capability in PhoneHost.services. Null or missing: its message stays a line. */
public interface FilmServices {
    public val films: FilmDoor?
}
