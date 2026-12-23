package studio.kernel

private fun Collection<Problem>.snapshot(): List<Problem> =
    if (isEmpty()) emptyList() else buildList(size) { addAll(this@snapshot) }

@ConsistentCopyVisibility
public data class Checked<out T> private constructor(
    val value: T,
    val warnings: List<Problem>,
) {
    public constructor(value: T, warnings: Collection<Problem> = emptyList()) : this(value, warnings.snapshot())
}

/** Content failures are ordinary results. Warnings travel with successful computations. */
public sealed interface Outcome<out T> {
    @ConsistentCopyVisibility
    public data class Ok<T> private constructor(
        val value: T,
        val warnings: List<Problem>,
    ) : Outcome<T> {
        public constructor(value: T, warnings: Collection<Problem> = emptyList()) : this(value, warnings.snapshot())
    }

    @ConsistentCopyVisibility
    public data class Err private constructor(
        val problems: List<Problem>,
    ) : Outcome<Nothing> {
        public constructor(problems: Collection<Problem>) : this(problems.snapshot())
    }

    public fun getOrNull(): T? = (this as? Ok)?.value

    public fun problemsOrEmpty(): List<Problem> =
        when (this) {
            is Ok -> warnings
            is Err -> problems
        }

    public fun <R> map(transform: (T) -> R): Outcome<R> =
        when (this) {
            is Ok -> Ok(transform(value), warnings)
            is Err -> this
        }

    public fun <R> flatMap(transform: (T) -> Outcome<R>): Outcome<R> =
        when (this) {
            is Err -> {
                this
            }

            is Ok -> {
                val next = transform(value)
                when {
                    warnings.isEmpty() -> next
                    next is Ok -> Ok(next.value, warnings + next.warnings)
                    else -> Err(warnings + next.problemsOrEmpty())
                }
            }
        }

    public fun <U> zip(other: Outcome<U>): Outcome<Pair<T, U>> = zip(other, ::Pair)

    public fun <U, R> zip(
        other: Outcome<U>,
        combine: (T, U) -> R,
    ): Outcome<R> {
        val all = problemsOrEmpty() + other.problemsOrEmpty()
        return if (this is Ok && other is Ok) Ok(combine(value, other.value), all) else Err(all)
    }
}
