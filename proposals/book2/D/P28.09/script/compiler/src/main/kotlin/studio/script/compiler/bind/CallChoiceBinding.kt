package studio.script.compiler.bind

/** Resolved option order, effective say text and the first continuation on each reachable path. */
internal object CallChoiceBinding {
    enum class Next { CallContext, CallEnded, Other }
    data class Path(val next: Next, val contact: String?)
    data class Option(
        val label: String,
        val roles: List<String>,
        val say: String? = null,
        val paths: List<Path> = emptyList(),
        val onTimeout: Boolean = false,
    )

    sealed interface Result
    data object Unbound : Result
    data class Invalid(val code: String, val option: Int? = null) : Result

    /** Presentation metadata only. Indices refer to the original choice, including the timeout target. */
    data class Ring(
        val from: String,
        val deadlineSec: Int?,
        val answer: Int?,
        val decline: Int?,
        val message: Int?,
        val onTimeout: Int?,
    ) : Result {
        val presentation: String get() = "call.incoming"
        val durationMs: Long? get() = deadlineSec?.times(1000L)
    }

    fun bind(
        present: String?,
        from: String?,
        options: List<Option>,
        deadlineSec: Int? = null,
    ): Result {
        if (present != "call") return Unbound
        if (from.isNullOrBlank()) return Invalid("BIND_CALL_FROM")
        if (options.isEmpty()) return Invalid("BIND_CALL_ROLE")
        // The waiting profile supports two through six whole three-second cycles.
        if (deadlineSec != null && (deadlineSec !in 6..18 || deadlineSec % 3 != 0)) return Invalid("BIND_CALL_TIME")
        val indices = mutableMapOf<String, Int>()
        for ((index, option) in options.withIndex()) {
            val role = option.roles.singleOrNull() ?: return Invalid("BIND_CALL_ROLE", index)
            if (indices.put(role, index) != null) return Invalid("BIND_CALL_ROLE_TWICE", index)
            when (role) {
                "message" -> if (option.label.isBlank() || option.say != option.label) {
                    return Invalid("BIND_CALL_ROLE_MESSAGE", index)
                }
                "answer" -> if (option.paths.isEmpty() || option.paths.any {
                        it.contact != from || it.next == Next.Other
                    }
                ) return Invalid("BIND_CALL_ROLE_ANSWER", index)
                "ringout" -> if (deadlineSec == null) return Invalid("BIND_CALL_TIME", index)
                "decline" -> Unit
                else -> return Invalid("BIND_CALL_ROLE", index)
            }
            if (option.onTimeout && role != "ringout") return Invalid("BIND_CALL_TIMEOUT", index)
        }
        if (deadlineSec != null && "ringout" !in indices) return Invalid("BIND_CALL_TIMEOUT")
        return Ring(from, deadlineSec, indices["answer"], indices["decline"], indices["message"], indices["ringout"])
    }
}
