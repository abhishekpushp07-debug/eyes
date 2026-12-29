package studio.script.model.ir

public enum class ViewKind { PIN, FILE, THREAD }

public data class ViewKey(public val kind: ViewKind, public val id: String) {
    init { require(id.isNotBlank()) }
}

/** Resolved timing in seconds. No pack tag is assigned here. */
public data class ViewCue(public val target: ViewKey, public val settle: Int = 2, public val fallback: Int = 20) {
    init {
        require(settle in 1..5 && fallback in 8..45)
    }
}
