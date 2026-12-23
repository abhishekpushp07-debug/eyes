package studio.kernel

import java.util.Collections

/** A completed registry is independent of the builder and preserves registration order. */
public class Registry<K : Any, V : Any> private constructor(
    private val entries: Map<K, V>,
) {
    public val keys: List<K> = Collections.unmodifiableList(entries.keys.toList())

    public operator fun get(key: K): V? = entries[key]

    public class Builder<K : Any, V : Any> internal constructor() {
        private val items = linkedMapOf<K, V>()
        private val problems = mutableListOf<Problem>()

        public fun register(
            key: K,
            value: V,
        ) {
            if (key in items) {
                problems.add(Problem(ProblemCode.BIND_DUPLICATE_KEY, Severity.ERROR, "Duplicate registry key: $key"))
            } else {
                items[key] = value
            }
        }

        internal fun finish(): Outcome<Registry<K, V>> =
            if (problems.isEmpty()) Outcome.Ok(Registry(items.toMap())) else Outcome.Err(problems.toList())
    }

    public companion object {
        public fun <K : Any, V : Any> build(block: Builder<K, V>.() -> Unit): Outcome<Registry<K, V>> =
            Builder<K, V>().apply(block).finish()
    }
}
