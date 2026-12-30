package studio.ui.phone.envelope

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/** One word for whoever does not know that the story waits for his finger. It comes once, late, and not after a touch. */
@Stable
internal class Hint(
    private var touched: Boolean = false,
) {
    var shown by mutableStateOf(false)
        private set

    suspend fun wait() {
        delay(LATE_MS)
        shown = !touched
    }

    fun touch() {
        touched = true
        shown = false
    }

    companion object {
        const val LATE_MS = 8_000L
        val saver: Saver<Hint, Boolean> = Saver({ it.touched }, ::Hint)
    }
}
