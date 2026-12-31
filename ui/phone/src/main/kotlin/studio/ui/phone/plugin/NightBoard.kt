package studio.ui.phone.plugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.script.model.ir.Target

/**
 * The night that the player lays out himself, for an app that does not see the tool that draws it. One for each playback:
 * he finds it as he left it, whether a question or his own hand opens it.
 */
@Stable
public class NightBoard(
    /** Whether anything that he has kept has a time. */
    public val lies: @Composable () -> Boolean,
    /** The paper of a thing on the line, open at the place it speaks of. Null when the thing has no paper to open. */
    public val paper: (Target) -> (@Composable () -> Unit)?,
    /** The line, and no question with it. A message opens in its own chat; [NightBoard] hands over every other source. */
    public val draw: @Composable (open: (Target) -> Unit) -> Unit,
) {
    /** He has turned his board into the line. It stays so while he reads what he touched there. */
    public var open: Boolean by mutableStateOf(false)
}
