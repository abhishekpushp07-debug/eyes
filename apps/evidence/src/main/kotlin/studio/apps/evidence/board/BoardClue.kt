package studio.apps.evidence.board

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.staticCompositionLocalOf
import studio.kernel.PinId
import studio.ui.phone.plugin.AppPluginHost

/** A viewer may request a part once, after it has bound the current question and display policy. */
internal class RestoredViewer(
    val stills: Boolean,
    val page: Int,
    read: () -> String?,
) {
    private var pending: (() -> String?)? = read

    fun takeRegion(selectable: (String) -> Boolean): String? {
        val read = pending ?: return null
        pending = null
        return read()?.takeIf(selectable)
    }
}

private data class ViewerSelection(
    val model: String,
    val region: String?,
    val stills: Boolean,
    val page: Int,
) {
    fun display(
        allow3d: Boolean,
        pageCount: Int,
    ): ViewerSelection? {
        if (pageCount < FIRST_PAGE) return null
        val photos = stills || !allow3d
        if (photos && page !in FIRST_PAGE until pageCount) return null
        return copy(stills = photos)
    }
}

private const val FIRST_PAGE = 0

internal val LocalBoardClue = staticCompositionLocalOf<BoardClue?> { null }

@Stable
internal class BoardClue(
    pin: HeldPin,
    private val current: () -> String?,
) {
    val key = pin.key
    val scope = current()
    private val held = !pin.player
    private var viewer: ViewerSelection? = null
    private var restored = false
    private var expired = false

    private fun active(): Boolean {
        if (scope == null || scope != current()) expired = true
        return !expired
    }

    /** Call once after the model and photographs for this held grant have been resolved. */
    fun takeViewer(
        model: String,
        allow3d: Boolean,
        pageCount: Int,
    ): RestoredViewer? {
        if (!restored) return null
        restored = false
        val saved = viewer
        viewer = null
        if (!active() || saved == null || saved.model != model) return null
        val open = saved.display(allow3d, pageCount) ?: return null
        viewer = open
        return RestoredViewer(open.stills, open.page) {
            if (viewer === open && active()) {
                viewer = open.copy(region = null)
                open.region
            } else {
                null
            }
        }
    }

    /** Publishing a fresh interaction cancels any deferred selection from a previous opening. */
    fun preview(
        model: String,
        region: String?,
        stills: Boolean,
        page: Int,
    ) {
        closeViewer()
        if (held && active() && model.isNotBlank() && page >= FIRST_PAGE) {
            viewer = ViewerSelection(model, region, stills, if (stills) page else FIRST_PAGE)
        }
    }

    fun closeViewer() {
        restored = false
        viewer = null
    }

    fun retire() {
        expired = true
        closeViewer()
    }

    fun save(): List<String>? {
        if (!held || !active()) return null
        val open = viewer ?: return arrayListOf(key)
        return arrayListOf(key, open.model, open.region.orEmpty(), open.stills.toString(), open.page.toString())
    }

    companion object {
        private const val DETAIL = 1
        private const val VIEWER = 5

        fun restore(
            saved: List<*>?,
            board: BoardState,
            current: () -> String?,
        ): BoardClue? {
            val key = saved?.firstOrNull() as? String ?: return null
            val pin = board[key]?.takeUnless { it.player } ?: return null
            val clue = BoardClue(pin, current)
            return when (saved.size) {
                DETAIL -> {
                    clue
                }

                VIEWER -> {
                    clue.apply {
                        viewer = saved.selection() ?: return null
                        restored = true
                    }
                }

                else -> {
                    null
                }
            }
        }
    }
}

private fun List<*>.selection(): ViewerSelection? {
    val (_, asset, part, mode, index) = this
    val model = (asset as? String)?.takeIf { it.isNotBlank() } ?: return null
    val region = part as? String ?: return null
    val stills = (mode as? String)?.toBooleanStrictOrNull() ?: return null
    val page = (index as? String)?.toIntOrNull() ?: return null
    if (page < FIRST_PAGE || (!stills && page != FIRST_PAGE)) return null
    return ViewerSelection(model, region.takeIf { it.isNotBlank() }, stills, page)
}

/** Use a playback-specific key independent of the activity's new host and renderer instances. */
@Composable
internal fun rememberBoardClue(
    host: AppPluginHost,
    board: BoardState,
    returning: PinId? = null,
): MutableState<BoardClue?> {
    val registry = LocalSaveableStateRegistry.current
    val choice =
        remember(registry, host) {
            val scope = host.session.clueScope()
            val saved = scope?.let { registry?.consumeRestored(it) as? List<*> }
            val clue = BoardClue.restore(saved ?: returning?.let { listOf(it.value) }, board, host.session::clueScope)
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
        onDispose {
            entry?.unregister()
            selected?.retire()
        }
    }
    return choice
}
