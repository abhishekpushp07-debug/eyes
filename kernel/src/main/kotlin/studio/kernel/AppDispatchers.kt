package studio.kernel

import kotlin.coroutines.CoroutineContext

/** Execution contexts supplied by the host, with no dependency on a coroutine runtime. */
public data class AppDispatchers(
    public val main: CoroutineContext,
    public val default: CoroutineContext,
    public val io: CoroutineContext,
)
