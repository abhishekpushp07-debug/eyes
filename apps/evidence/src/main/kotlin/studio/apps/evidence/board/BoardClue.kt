package studio.apps.evidence.board

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.staticCompositionLocalOf
import studio.ui.phone.plugin.AppPluginHost

/** No bitmap, renderer, text, completed answer or engine callback is retained. */
internal data class UnconfirmedViewer(
    val model: String,
    val region: String?,
)

internal val LocalBoardClue = staticCompositionLocalOf<BoardClue?> { null }

@Stable
internal class BoardClue(
    pin: HeldPin,
    private val current: () -> String?,
) {
    val key = pin.key
    val scope = current()
    private val held = !pin.player
    private var viewer: UnconfirmedViewer? = null
    private var expired = false

    private fun active(): Boolean {
        if (scope == null || scope != current()) expired = true
        return !expired
    }

    /** The viewer must validate the model, active question and selectable region before calling select. */
    fun pending(model: String): UnconfirmedViewer? = viewer?.takeIf { it.model == model && active() }

    fun preview(
        model: String,
        region: String?,
    ) {
        if (held && active()) viewer = UnconfirmedViewer(model, region)
    }

    fun closeViewer() {
        viewer = null
    }

    fun save(): List<String>? {
        if (!held || !active()) return null
        val open = viewer ?: return arrayListOf(key)
        return arrayListOf(key, open.model, open.region.orEmpty())
    }

    companion object {
        private const val DETAIL = 1
        private const val VIEWER = 3
        private const val MODEL = 1

        fun restore(
            saved: List<*>?,
            board: BoardState,
            current: () -> String?,
        ): BoardClue? {
            val key = saved?.firstOrNull() as? String ?: return null
            val pin = board[key]?.takeUnless { it.player } ?: return null
            val clue = BoardClue(pin, current)
            if (saved.size == VIEWER) {
                val model = saved[MODEL] as? String ?: return null
                val region = saved.last() as? String ?: return null
                if (model.isBlank()) return null
                clue.preview(model, region.takeIf { it.isNotBlank() })
            } else if (saved.size != DETAIL) {
                return null
            }
            return clue
        }
    }
}

/** Use a playback-specific key independent of the activity's new host and renderer instances. */
@Composable
internal fun rememberBoardClue(
    host: AppPluginHost,
    board: BoardState,
): MutableState<BoardClue?> {
    val registry = LocalSaveableStateRegistry.current
    val choice =
        remember(registry, host) {
            val scope = host.session.clueScope()
            val saved = scope?.let { registry?.consumeRestored(it) as? List<*> }
            val clue = BoardClue.restore(saved, board, host.session::clueScope)
            mutableStateOf(clue?.takeIf { it.scope == scope })
        }
    // Capture each tap's question, including a new question that arrives while the board stays mounted.
    val selected = choice.value
    DisposableEffect(registry, selected) {
        val entry =
            selected?.scope?.let { key ->
                registry?.registerProvider(key) {
                    if (choice.value === selected) selected.save() else null
                }
            }
        onDispose { entry?.unregister() }
    }
    return choice
}
