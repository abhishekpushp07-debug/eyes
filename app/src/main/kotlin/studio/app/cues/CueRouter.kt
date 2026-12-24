package studio.app.cues

internal data class CuePair(
    val sound: String?,
    val haptic: String?,
)

internal interface CueTarget {
    fun sound(id: String)

    fun haptic(id: String)

    fun bed(
        id: String?,
        fadeMs: Int,
    )

    fun tension(level: Float)
}

/** Session-local reveal identity is shared by the row and notification paths. */
internal class CueRouter<Item : Any>(
    private val resolve: (String, Boolean) -> CuePair?,
    private val output: CueTarget,
    private val debugUnknown: ((String) -> Unit)? = null,
) {
    private val seen = mutableSetOf<Item>()
    private val unresolved = mutableSetOf<String>()
    var paused = false
    var restoring = false
    private val muted get() = paused || restoring

    fun cue(
        id: String,
        item: Item?,
        focused: Boolean,
    ) {
        // Consume replayed identities even when muted. Late duplicate paths must remain silent.
        if (item != null && !seen.add(item)) return
        if (muted) return
        val pair = resolve(id, focused)
        // Both the resolver and the output can synchronously interrupt this playback.
        if (muted) return
        if (pair == null) {
            reportUnknown(id)
            return
        }
        pair.sound?.let(output::sound)
        if (!muted) pair.haptic?.let(output::haptic)
    }

    private fun reportUnknown(id: String) {
        if (debugUnknown != null && unresolved.add(id)) debugUnknown.invoke(id)
    }

    fun bed(
        id: String?,
        fadeMs: Int,
    ) {
        if (!muted) output.bed(id, fadeMs)
    }

    fun tension(level: Float) {
        if (!muted) output.tension(level)
    }
}
