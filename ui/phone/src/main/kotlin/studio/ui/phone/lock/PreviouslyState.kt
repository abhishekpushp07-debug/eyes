package studio.ui.phone.lock

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.PersistentList
import studio.engine.query.CaseFile.Scene

/**
 * Which card lies on the lock of one return. The lock itself lies in front of them, with the way in, and again behind them,
 * without it. Nothing turns by itself.
 */
@Stable
internal class PreviouslyState(
    private val moments: PersistentList<Scene>,
) {
    private var at by mutableIntStateOf(LOCK)

    /** Null while the lock itself is on top. */
    val moment: Scene? get() = moments.getOrNull(at)
    val offered: Boolean get() = at == LOCK && moments.isNotEmpty()

    fun turn() {
        if (at < moments.size) at++
    }

    fun back() {
        if (at > LOCK) at--
    }

    private companion object {
        const val LOCK = -1
    }
}
