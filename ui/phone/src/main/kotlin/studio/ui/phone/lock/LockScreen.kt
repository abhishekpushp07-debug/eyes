package studio.ui.phone.lock

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.StoryInstant
import studio.ui.phone.notify.NoticeGroup

internal sealed interface Unlock<out C> {
    data object Home : Unlock<Nothing>

    data class Open<C>(
        val context: C,
    ) : Unlock<C>
}

/** While a finger is down, preserve the hit targets and the text the player touched. */
@Immutable
internal data class LockScreen<C : Any>(
    val minute: StoryInstant?,
    val rows: PersistentList<NoticeGroup<C>>,
    val heldRows: PersistentList<NoticeGroup<C>>? = null,
    val lockText: String? = null,
) {
    constructor(
        minute: StoryInstant?,
        rows: List<NoticeGroup<C>>,
        lockText: String? = null,
    ) : this(minute, rows.toPersistentList(), null, lockText)

    val clock: String? get() = minute?.clock?.format()
    val date: String? get() = minute?.date?.format()
    val visibleRows: PersistentList<NoticeGroup<C>> get() = heldRows ?: rows

    fun press(): LockScreen<C> = copy(heldRows = visibleRows)

    fun release(): LockScreen<C> = copy(heldRows = null)

    fun tap(sequence: Long): Unlock<C>? {
        val target = visibleRows.firstOrNull { it.newest.seq == sequence }?.newest?.context ?: return null
        if (rows.none { it.newest.context == target }) return null
        return Unlock.Open(target)
    }

    fun swipeUp(startedOnEmptySpace: Boolean): Unlock<C>? = if (startedOnEmptySpace) Unlock.Home else null
}
