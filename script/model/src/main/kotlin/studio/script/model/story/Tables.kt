package studio.script.model.story

private const val ONCE = 1

/** Every key that stands on more than one row. */
internal fun <T, K> List<T>.repeated(key: (T) -> K): Set<K> =
    groupingBy(key)
        .eachCount()
        .filterValues { it > ONCE }
        .keys
