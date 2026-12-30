package studio.ui.phone.glass

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import studio.engine.session.Intent
import studio.engine.session.TitleSession

/**
 * Who has the glass. A photo, a paper, a room or the bench lies over the whole phone, in a window of its own or around it, and
 * the phone cannot draw over that. So it says that it is there: behind it no clock runs on a question that nobody has seen. And
 * when somebody calls it steps aside, stays as it was left, and is there again when the call is over or small.
 */
@Stable
public class Glass {
    private var pages by mutableIntStateOf(NOBODY)

    /** A call stands in front. A page that lies over the phone is not to be seen, heard or touched as long as this is so. */
    public var called: Boolean by mutableStateOf(false)
        internal set
    private val covered get() = pages > NOBODY && !called

    /** The page around this call lies over the phone. */
    @Composable
    public fun Covered() {
        DisposableEffect(this) {
            pages++
            onDispose { pages-- }
        }
    }

    @Composable
    internal fun Tells(owner: TitleSession) {
        LaunchedEffect(this, owner) { snapshotFlow { covered }.collect { owner.intent(Intent.Covered(it)) } }
    }

    private companion object {
        const val NOBODY = 0
    }
}

/** Null where no phone is played, such as in a picture of one page. */
public val LocalGlass: ProvidableCompositionLocal<Glass?> = staticCompositionLocalOf { null }

/** The one way to a window of its own over the phone. */
@Composable
public fun GlassWindow(
    close: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    page: @Composable () -> Unit,
) {
    val glass = LocalGlass.current
    glass?.Covered()
    Dialog(close, properties) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val aside = glass?.called == true
        SideEffect { window?.decorView?.visibility = if (aside) View.GONE else View.VISIBLE }
        page()
    }
}
