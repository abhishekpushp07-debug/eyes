package studio.ui.phone.shell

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
