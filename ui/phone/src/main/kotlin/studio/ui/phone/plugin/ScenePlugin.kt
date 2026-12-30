package studio.ui.phone.plugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import studio.engine.session.SessionState

/**
 * A room that a phase draws itself, in place of the plain page of narration. It stays from its first word to its last, so it
 * takes the questions that are asked in it, and he goes out of it to fetch something from his phone (`LocalArgumentLinks`).
 */
@Stable
public interface ScenePlugin {
    /** The name of the room that is open at [frame], or null: then the phone draws its own page. */
    public fun open(frame: SessionState): String?

    /** [covered]: a question from outside lies over the lower part. [hurry] lets the story go on, like a touch on the plain page. */
    @Composable
    public fun Scene(
        covered: Boolean,
        hurry: () -> Unit,
    )
}
