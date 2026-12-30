package studio.ui.phone.glass

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.script.model.ir.Presentation

/**
 * Who has the glass. A photo, a paper, a room or the bench lies over the whole phone, in a window of its own or around it, and
 * the phone cannot draw over that. So it says that it is there: behind it no clock begins on a question that nobody has seen.
 * And when somebody calls it steps aside, stays as it was left, and is there again when the call is over or small.
 */
@Stable
public class Glass(
    private val owner: TitleSession,
) {
    private var pages by mutableIntStateOf(NOBODY)

    /** A call stands in front. */
    public var called: Boolean by mutableStateOf(false)
        internal set

    /** A page of his own lies between him and the phone. */
    public val covered: Boolean get() = pages > NOBODY && !called

    /**
     * The page around this lies over the phone. While the answer is true a call or the lock stands in front, and nobody may
     * see, hear or touch the page: draw it inside a [GlassPage]. It has to [close] with the evening, and when a question
     * comes that opens a tool by itself, unless it is [about] this page. Whoever leaves the title takes the phone away and
     * closes nothing in it.
     */
    @Composable
    public fun Covered(
        about: () -> Boolean = { false },
        close: () -> Unit,
    ): Boolean {
        val state = owner.state.collectAsState()
        val known = remember(this) { state.value.tool() }
        val asks by rememberUpdatedState(about)
        val stays by remember(this) {
            derivedStateOf { state.value.run { status in open && ((tool() ?: known) == known || asks()) } }
        }
        val leave by rememberUpdatedState(close)
        LaunchedEffect(stays) { if (!stays) leave() }
        DisposableEffect(this) {
            pages++
            onDispose { pages-- }
        }
        val locked by remember(this) { derivedStateOf { state.value.director.locked } }
        return called || locked
    }

    @Composable
    internal fun Tells() {
        LaunchedEffect(this) { snapshotFlow { covered }.collect { owner.intent(Intent.Covered(it)) } }
    }

    private companion object {
        const val NOBODY = 0
        val open = setOf(SessionStatus.PLAYING, SessionStatus.CLOSED)
    }
}

/** The question whose tool opens by itself. One that is asked in the chat waits there. */
private fun SessionState.tool(): Int? = interaction?.takeIf { it.present == Presentation.TOOL }?.index

/** Null where no phone is played, such as in a picture of one page. */
public val LocalGlass: ProvidableCompositionLocal<Glass?> = staticCompositionLocalOf { null }

/** The one way to a window of its own over the phone. A question [about] what it shows does not close it. */
@Composable
public fun GlassWindow(
    close: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    about: () -> Boolean = { false },
    page: @Composable () -> Unit,
) {
    val aside = LocalGlass.current?.Covered(about, close) == true
    Dialog(close, properties) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.decorView?.visibility = if (aside) View.GONE else View.VISIBLE }
        GlassPage(aside, page)
    }
}

/**
 * The inside of a page that lies over the phone. While something stands in front it sleeps, and what plays in it rests, as it
 * does behind another app. It wakes up silent and where it was: only his own touch lets it go on.
 */
@Composable
public fun GlassPage(
    aside: Boolean,
    page: @Composable () -> Unit,
) {
    val life = rememberLifecycleOwner(if (aside) Lifecycle.State.CREATED else Lifecycle.State.RESUMED)
    CompositionLocalProvider(LocalLifecycleOwner provides life, content = page)
}

/**
 * What lies in the phone itself, under a call that stands in front of it: an app, a tool. What runs there rests, whether it
 * can be heard or not (decision 139). The lock is not in here, for it has to listen from its first moment.
 */
@Composable
internal fun UnderCall(page: @Composable () -> Unit) {
    val glass = LocalGlass.current ?: return page()
    GlassPage(glass.called, page)
}
