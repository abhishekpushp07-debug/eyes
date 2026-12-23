package studio.kernel

import java.util.Collections

/** Collect diagnostics in encounter order. Only require stops the current validation. */
public class ValidationScope
    @PublishedApi
    internal constructor() {
        private val found = mutableListOf<Problem>()

        public fun check(
            condition: Boolean,
            code: ProblemCode,
            ref: SourceRef? = null,
            message: () -> String,
        ) {
            if (!condition) found.add(Problem(code, Severity.ERROR, message(), ref))
        }

        public fun warn(
            condition: Boolean,
            code: ProblemCode,
            ref: SourceRef? = null,
            message: () -> String,
        ) {
            if (!condition) found.add(Problem(code, Severity.WARNING, message(), ref))
        }

        public fun require(
            condition: Boolean,
            code: ProblemCode,
            ref: SourceRef? = null,
            message: () -> String,
        ) {
            if (!condition) {
                check(false, code, ref, message)
                throw Stop(this)
            }
        }

        @PublishedApi
        internal fun <T> evaluate(block: ValidationScope.() -> T): Outcome<T> {
            val value =
                try {
                    block()
                } catch (stop: Stop) {
                    if (stop.scope !== this) throw stop
                    return Outcome.Err(snapshot())
                }
            val issues = snapshot()
            return if (issues.any { it.severity == Severity.ERROR }) Outcome.Err(issues) else Outcome.Ok(value, issues)
        }

        private fun snapshot(): List<Problem> = Collections.unmodifiableList(found.toList())

        // Private local control flow only. Genuine programming errors must never turn into diagnostics.
        private class Stop(
            val scope: ValidationScope,
        ) : RuntimeException(null, null, false, false)
    }

public inline fun <T> validate(crossinline block: ValidationScope.() -> T): Outcome<T> =
    ValidationScope().evaluate { block() }
