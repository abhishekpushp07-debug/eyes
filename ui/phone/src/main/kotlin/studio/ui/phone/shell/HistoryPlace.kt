package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf

/** The page whose reader stands among older messages. A page that leaves never clears its successor. */
@Stable
public class HistoryPlace {
    private var reader by mutableStateOf<Any?>(null)
    public val reading: Boolean get() = reader != null

    internal fun report(
        page: Any,
        reading: Boolean,
    ) {
        if (reading || reader === page) reader = page.takeIf { reading }
    }
}

public val LocalHistoryPlace: ProvidableCompositionLocal<HistoryPlace?> = staticCompositionLocalOf { null }

/** While its player reads older messages, a conversation keeps the phone from pulsing. A Back preview is not read. */
@Composable
public fun reportHistory(scrolledBack: () -> Boolean) {
    val place = LocalHistoryPlace.current
    if (place == null || LocalPhonePreview.current) return
    val page = remember { Any() }
    LaunchedEffect(place, scrolledBack) {
        try {
            snapshotFlow(scrolledBack).collect { place.report(page, it) }
        } finally {
            place.report(page, false)
        }
    }
}
