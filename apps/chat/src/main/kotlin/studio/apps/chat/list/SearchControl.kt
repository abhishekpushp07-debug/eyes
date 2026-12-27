package studio.apps.chat.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import studio.apps.chat.rememberControlAction

private const val TARGET = 48
private const val THRESHOLD = 68
private const val START = 0f

@Composable
internal fun searchControl(
    entry: SearchEntry,
    scope: SearchScope,
    label: String,
    glyph: @Composable () -> Unit,
) {
    val open = rememberControlAction { entry.open(scope) }
    val button =
        Modifier
            .size(TARGET.dp)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = entry.description(label)
                if (entry.enabled) onClick(action = open) else disabled()
            }.clickable(enabled = entry.enabled, role = Role.Button) { if (!open()) return@clickable }
    Box(button, contentAlignment = Alignment.Center) { glyph() }
}

@Composable
internal fun Modifier.pullToSearch(entry: SearchEntry): Modifier {
    if (!entry.enabled) return this
    val threshold = with(LocalDensity.current) { THRESHOLD.dp.toPx() }
    val active = rememberControlAction { true }
    val connection =
        remember(entry, active, threshold) {
            object : NestedScrollConnection {
                private var distance = START

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (source != NestedScrollSource.UserInput) return Offset.Zero
                    distance = (distance + available.y).coerceAtLeast(START)
                    if (consumed.y < START) distance = START
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (distance >= threshold && active()) entry.open(SearchScope.All)
                    distance = START
                    return Velocity.Zero
                }
            }
        }
    return nestedScroll(connection)
}
