package studio.apps.chat.composer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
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
    private var stateGeneration = INITIAL

    // A resize can retire the only drawn token without publishing any new session state.
    // Observe just that invalidation. Taking a token during composition must never write a snapshot.
    private var surfaceGeneration by mutableLongStateOf(INITIAL)
    private val generation get() = stateGeneration + surfaceGeneration
    private var observedVersion: Long? = null
    private var claimedToken: InputToken? = null
    private var pressedAtMs = INITIAL

    /** A rewind can revisit a previously observed version number. Never reuse its old controls. */
    private fun observe(): Long {
        val version = currentVersion()
        if (version != observedVersion) {
            observedVersion = version
            stateGeneration++
            claimedToken = null
        }
        return version
    }

    @Synchronized
    fun drawn(): InputToken = InputToken(observe(), generation)

    @Synchronized
    fun invalidateControls() {
        surfaceGeneration++
    }

    @Synchronized
    fun enabled(
        token: InputToken,
        nowMs: Long,
    ): Boolean {
        if (token.version != observe() || token.generation != generation) return false
        return claimedToken?.version != token.version || nowMs - pressedAtMs >= LOCK_MS
    }

    /** Claim synchronously before posting. Every option in a tray shares this same guard. */
    fun press(
        token: InputToken,
        nowMs: Long,
        post: (Long) -> Unit,
    ): Boolean =
        pressIfAccepted(token, nowMs) {
            post(it)
            true
        }

    /** A late rejection must not consume the next valid press, or clear a newer claim. */
    fun pressIfAccepted(
        token: InputToken,
        nowMs: Long,
        accept: (Long) -> Boolean,
    ): Boolean {
        synchronized(this) {
            if (!enabled(token, nowMs)) return false
            claimedToken = token
            pressedAtMs = nowMs
        }
        val accepted = accept(token.version)
        if (!accepted) {
            synchronized(this) {
                // A resize retires the drawn token while its acceptance callback can still be running.
                if (claimedToken == token && pressedAtMs == nowMs) claimedToken = null
            }
        }
        return accepted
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
        return guard.pressIfAccepted(token, nowMs) { tray.pick(index, nowMs) }
    }

    fun message(
        menu: MessageMenu,
        key: Long,
        action: SelectionAction,
        nowMs: Long,
    ): Boolean {
        if (!guard.enabled(token, nowMs) || !menu.canChoose(key, action)) return false
        if (action == SelectionAction.INFO) return menu.choose(key, action)
        return guard.pressIfAccepted(token, nowMs) { menu.choose(key, action) }
    }
}
