package studio.ui.phone.examine

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import studio.engine.director.DirectorMode
import studio.engine.phone.Examination
import studio.engine.phone.examination
import studio.engine.query.InteractionView
import studio.engine.query.ThreadRow
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.ui.phone.plugin.ImageSlot
import studio.ui.phone.shell.visibleTool

/** Somebody's phone that nobody has opened yet. Null: the shell draws its pages. */
internal val LocalShutPhone = staticCompositionLocalOf<ShutPhone?> { null }

/**
 * Wherever the shell would draw a page of a shut phone it draws this glass, so not a word behind it is on the screen
 * or in the ear. One touch brings the pad, as soon as the story asks for the code.
 */
@Stable
internal class ShutPhone(
    private val session: TitleSession,
    private val title: TitlePack,
    private val owner: Device,
    private val images: ImageSlot?,
) {
    private var touched by mutableStateOf(false)

    /** [wake] is what a touch does besides. */
    @Composable
    fun glass(wake: () -> Unit = {}) {
        val frame by session.state.collectAsState()
        val rows by lying()
        var last by remember(this) { mutableStateOf<Examination?>(null) }
        // A frame that was overtaken while it was read says nothing. The glass stays as it is.
        val visit = session.examination(frame, title) ?: last
        last = visit
        val minute = visit?.now ?: frame.view.storyClock
        val phone = remember(minute, rows) { StrangerPhone(title, owner, minute, visit?.exam?.previews == true, rows) }
        strangerLock(phone, images) {
            touched = true
            wake()
        }
    }

    /** There with the first frame. A notice that drops in one frame later looks like a new message. */
    @Composable
    private fun lying(): State<List<ThreadRow>> {
        val scope = rememberCoroutineScope()
        return remember(this) {
            mutableStateOf(emptyList<ThreadRow>()).also { rows ->
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    session.selectors.threadRows.collect { rows.value = it }
                }
            }
        }
    }

    @Composable
    fun bringPad(pad: (InteractionView) -> Unit) {
        LaunchedEffect(this) {
            snapshotFlow { touched }.filter { it }.collect {
                val asked =
                    session.state
                        .mapNotNull { frame ->
                            frame.visibleTool()?.takeIf { it.tool == UNLOCK }
                        }.first()
                touched = false
                pad(asked)
            }
        }
    }

    /** What comes meanwhile is a notice on the glass. The story waits for no page that nobody can reach. */
    @Composable
    fun passNotices() {
        LaunchedEffect(this) {
            session.state.map { it.director }.filterNot { it.locked }.collect { story ->
                val waiting = story.notices.lastOrNull()?.takeIf { story.mode == DirectorMode.WAITING_FOCUS }
                if (waiting != null) {
                    session.intent(Intent.Focus(waiting.context))
                } else if (story.mode == DirectorMode.IDLE && story.focus is OpContext.InThread) {
                    session.intent(Intent.Focus(null))
                }
            }
        }
    }
}

internal const val UNLOCK: String = "unlock"
