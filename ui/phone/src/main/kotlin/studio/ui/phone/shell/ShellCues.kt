package studio.ui.phone.shell

import androidx.compose.runtime.Immutable
import studio.ui.phone.notify.notificationOverrides

internal enum class ShellEvent { Open, Close, Unlock, Lock, Home, Shade, Dialog }

internal data class ShellCue(
    val sound: String?,
    val touch: String?,
)

private const val COOLDOWN_MS = 80L
private val silent = ShellCue(null, null)
private val defaults =
    mapOf(
        ShellEvent.Open to silent,
        ShellEvent.Close to silent,
        ShellEvent.Unlock to ShellCue("ui.unlock", "soft"),
        ShellEvent.Lock to ShellCue("ui.lock", "soft"),
        ShellEvent.Home to silent,
        ShellEvent.Shade to ShellCue(null, "soft"),
        ShellEvent.Dialog to ShellCue(null, "tick"),
    )

internal class ShellCues(
    overrides: Map<ShellEvent, ShellCue>,
    private val request: (String) -> Unit,
) {
    private val table = defaults + overrides
    private val sent = mutableMapOf<String, Long>()

    fun play(
        event: ShellEvent,
        nowMs: Long,
    ) {
        val cue = table.getValue(event)
        cue.sound?.let { emit(it, nowMs) }
        cue.touch?.let { emit(it, nowMs) }
    }

    private fun emit(
        token: String,
        nowMs: Long,
    ) {
        val last = sent[token]
        if (last != null && nowMs - last < COOLDOWN_MS) return
        sent[token] = nowMs
        request(token)
    }
}

/** Title sets may change one channel of one event. Unknown names leave the built-in mapping intact. */
@Immutable
public class ShellCueOverrides(
    sounds: Map<String, String> = emptyMap(),
    touches: Map<String, String> = emptyMap(),
) {
    internal val notifications = notificationOverrides(sounds, touches)
    internal val entries: Map<ShellEvent, ShellCue> =
        defaults.mapValues { (event, cue) ->
            val name = event.name.lowercase()
            val sound = sounds[name]?.takeIf { it.isEmpty() || it in studio.ui.kit.tokens.Sounds.all }
            val touch = touches[name]?.takeIf { it in touchTokens }
            ShellCue((sound ?: cue.sound)?.ifEmpty { null }, (touch ?: cue.touch)?.ifEmpty { null })
        }

    private companion object {
        val touchTokens = setOf("", "tick", "soft", "confirm", "reject", "thud")
    }
}

internal fun ShellCues.transition(
    before: PhoneUiState<*>,
    next: PhoneUiState<*>,
    now: Long,
) {
    if (before.locked != next.locked) play(if (next.locked) ShellEvent.Lock else ShellEvent.Unlock, now)
    if (next.locked) return
    if (before.modal != next.modal && next.modal != null) play(ShellEvent.Dialog, now)
    val previous = (before.current as? PhoneRoute.App<*>)?.app
    val current = (next.current as? PhoneRoute.App<*>)?.app
    if (before.locked || previous == current) return
    if (previous != null) play(ShellEvent.Close, now)
    play(if (current == null) ShellEvent.Home else ShellEvent.Open, now)
}
