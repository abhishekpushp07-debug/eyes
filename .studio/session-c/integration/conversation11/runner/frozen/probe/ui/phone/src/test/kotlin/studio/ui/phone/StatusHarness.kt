package studio.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.TextStyle
import studio.kernel.StoryInstant
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.statusBar

public object StatusHarness {
    @Composable
    public fun render(time: StoryInstant, start: StoryInstant) {
        statusBar(rememberUpdatedState(time), StatusProfile("", 100, start), TextStyle.Default, {}) {}
    }
}
