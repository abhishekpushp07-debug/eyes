package androidx.compose.runtime

/** Newer than the desk's Compose; the same value, kept a little longer. */
fun <T> computedStateOf(calculation: () -> T): State<T> = derivedStateOf(calculation)
