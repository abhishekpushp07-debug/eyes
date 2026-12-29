package studio.script.compiler.bind

import java.math.BigDecimal
import java.math.RoundingMode

internal object LockStageBinding {
    enum class Kind { NARRATION, OUTCOME, OTHER }

    data class Stage<T : Any>(
        val anchor: T,
        val kind: Kind,
        val last: Boolean = false,
        val realTime: Boolean = false,
        val deadline: Boolean = false,
        val read: (String) -> String?,
    )

    data class Result<T>(val locks: Map<T, Long>, val error: String?, val at: T?)

    fun <T : Any> episode(stages: Iterable<Stage<T>>): Result<T> {
        val locks = linkedMapOf<T, Long>()
        for (stage in stages) {
            fun reject(code: String) = Result(emptyMap<T, Long>(), code, stage.anchor)
            val settle = stage.read("settle")
            when (stage.read("lock")) {
                null, "false" -> if (settle == null) continue else return reject("BIND_LOCK_SETTLE")
                "true" -> Unit
                else -> return reject("BIND_LOCK_VALUE")
            }
            if (stage.kind == Kind.OTHER) return reject("BIND_LOCK_KIND")
            if (stage.last) return reject("BIND_LOCK_LAST")
            if (stage.realTime || stage.deadline) return reject("BIND_LOCK_SPAN")
            if (stage.anchor in locks) return reject("BIND_LOCK_DUPLICATE")
            if (locks.size == 3) return reject("BIND_LOCK_TOO_MANY")
            locks[stage.anchor] = milliseconds(settle ?: "0") ?: return reject("BIND_LOCK_SETTLE")
        }
        return Result(locks.toMap(), null, null)
    }

    // Round up to preserve the minimum dark time.
    private fun milliseconds(text: String): Long? {
        val value = text.toBigDecimalOrNull() ?: return null
        if (value.signum() < 0 || value > BigDecimal.valueOf(Long.MAX_VALUE, 3)) return null
        if (value.signum() == 0) return 0
        if (value < BigDecimal.valueOf(1, 3)) return 1
        return value.movePointRight(3).setScale(0, RoundingMode.CEILING).longValueExact()
    }
}
