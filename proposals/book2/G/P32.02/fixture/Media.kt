package studio.script.model.ir

sealed interface Body {
    data class Media(val kind: String, val count: Int = 1) : Body
}
