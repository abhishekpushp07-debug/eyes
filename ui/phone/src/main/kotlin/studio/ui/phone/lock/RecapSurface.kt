package studio.ui.phone.lock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.query.CaseFile.Scene
import studio.ui.phone.notify.NoticeGroup

private const val EARLIER = 0.66f
private const val SINGLE = 1

/** The lock of one return. The moments of his road come when they are read, and he never waits for them. */
@Composable
internal fun <C : Any> recapSurface(
    recap: Recap<C>,
    style: LockStyle<C>,
    earlierLabel: String,
    resume: () -> Unit,
) {
    val road = LocalRoad.current ?: return recapLock(recap, style, earlierLabel, {}, resume)
    val moments = produceState<PersistentList<Scene>>(persistentListOf(), road) { value = road.moments() }.value
    val state = remember(moments) { PreviouslyState(moments) }
    previouslySurface(state, PreviouslyPhone(style, recap.minute, road.picture, resume)) { line ->
        recapLock(recap, style, earlierLabel, line, resume)
    }
}

@Composable
private fun <C : Any> recapLock(
    recap: Recap<C>,
    style: LockStyle<C>,
    earlierLabel: String,
    line: @Composable () -> Unit,
    resume: () -> Unit,
) {
    val rows =
        recap.rows.map { item ->
            val notice = item.row
            val text = if (item.earlier) "$earlierLabel · ${notice.preview}" else notice.preview
            NoticeGroup(notice.copy(preview = text), SINGLE)
        }
    lockSurface(
        LockScreen(recap.minute, rows),
        style,
        widgets = {
            LocalWidgetRows.current?.let { widgetSlot(it, style.heading.date) }
            line()
        },
        decorate = { seq ->
            if (recap.rows.any { it.earlier && it.row.seq == seq }) Modifier.alpha(EARLIER) else Modifier
        },
    ) { resume() }
}
