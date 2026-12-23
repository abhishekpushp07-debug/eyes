package studio.apps.chat.composer

import studio.apps.chat.gesture.MessageMenu
import studio.apps.chat.timeline.SelectionAction

private const val LOCK_MS = 400L
private const val INITIAL = 0L

/** A token describes the control as drawn. A resize or dismissed surface also retires the draw generation. */
internal data class InputToken(
    val version: Long,
    val generation: Long,
)

internal class InputGuard(
    private val currentVersion: () -> Long,
) {
    private var generation = INITIAL
    private var claimedVersion: Long? = null
    private var pressedAtMs = INITIAL

    @Synchronized
    fun drawn(): InputToken = InputToken(currentVersion(), generation)

    @Synchronized
    fun invalidateControls() {
        generation++
    }

    @Synchronized
    fun enabled(
        token: InputToken,
        nowMs: Long,
    ): Boolean {
        if (token.version != currentVersion() || token.generation != generation) return false
        return claimedVersion != token.version || nowMs - pressedAtMs >= LOCK_MS
    }

    /** Claim synchronously before posting. Every option in a tray shares this same guard. */
    fun press(
        token: InputToken,
        nowMs: Long,
        post: (Long) -> Unit,
    ): Boolean {
        synchronized(this) {
            if (!enabled(token, nowMs)) return false
            claimedVersion = token.version
            pressedAtMs = nowMs
        }
        post(token.version)
        return true
    }
}

/** Capture one instance per rendered state. The session still validates the version when consuming an intent. */
internal class GuardedControls(
    private val guard: InputGuard,
    private val token: InputToken,
) {
    fun send(
        flow: SendFlow,
        nowMs: Long,
    ): Boolean {
        if (flow.display.path != null) return false
        return when (flow.display.composer) {
            is ComposerState.Composing -> {
                // Finishing only reveals the line. Reserve the version claim for the next tap.
                if (!guard.enabled(token, nowMs)) return false
                flow.tap(nowMs)
                true
            }

            is ComposerState.Ready -> {
                guard.press(token, nowMs) { flow.tap(nowMs) }
            }

            is ComposerState.Ghost, ComposerState.Idle -> {
                false
            }
        }
    }

    fun option(
        tray: OptionTray,
        index: Int,
        nowMs: Long,
    ): Boolean {
        if (!tray.open || tray.options.getOrNull(index)?.enabled != true) return false
        return guard.press(token, nowMs) { tray.pick(index, nowMs) }
    }

    fun message(
        menu: MessageMenu,
        key: Long,
        action: SelectionAction,
        nowMs: Long,
    ): Boolean {
        if (!guard.enabled(token, nowMs) || !menu.canChoose(key, action)) return false
        if (action == SelectionAction.INFO) return menu.choose(key, action)
        return guard.press(token, nowMs) { menu.choose(key, action) }
    }
}
