package studio.kernel

public data class Checked<out T>(
    val value: T,
    val warnings: List<Problem> = emptyList(),
)

/** Content failures are ordinary results. Warnings travel with successful computations. */
public sealed interface Outcome<out T> {
    public data class Ok<T>(
        val value: T,
        val warnings: List<Problem> = emptyList(),
    ) : Outcome<T>

    public data class Err(
        val problems: List<Problem>,
    ) : Outcome<Nothing>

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
