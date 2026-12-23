package studio.kernel

public sealed interface Outcome<out T> {
    public data class Ok<T>(
        val value: T,
    ) : Outcome<T>

    public data class Err(
        val problems: List<Problem>,
    ) : Outcome<Nothing>
}
