package studio.apps.evidence.clip

internal enum class Handle { FROM, TO }

internal data class StretchHandles(val from: Int? = null, val to: Int? = null) {
    fun set(handle: Handle, frame: Int): StretchHandles = when (handle) {
        Handle.FROM -> copy(from = frame)
        Handle.TO -> copy(to = frame)
    }

    // A crossed pair remains editable. Never swap it into a different answer.
    fun range(): IntRange? = if (from != null && to != null && from <= to) from..to else null
}
