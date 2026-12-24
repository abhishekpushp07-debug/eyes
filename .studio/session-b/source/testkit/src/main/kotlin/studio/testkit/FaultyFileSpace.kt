package studio.testkit

import java.io.IOException

/** A synchronous fault injector. The test module supplies its own FileSpace adapter to avoid a dependency cycle. */
public class FaultyFileSpace(
    private val at: Int = Int.MAX_VALUE,
    private val crash: Boolean = false,
    private val partial: Boolean = false,
    private val failWrite: (Int) -> Boolean = { false },
) {
    public class Crash : Error()

    public var operations: Int = ZERO
        private set

    public var writeAt: Int = ZERO
        private set

    public var writes: Int = ZERO
        private set

    public fun <T> perform(action: () -> T): T {
        operations++
        if (operations == at && !crash) throw IOException("Injected file failure")
        val result = action()
        if (operations == at) throw Crash()
        return result
    }

    public fun write(
        bytes: ByteArray,
        action: (ByteArray) -> Unit,
    ) {
        writeAt = operations.inc()
        writes++
        if (failWrite(writes)) throw IOException("Injected write failure")
        if (partial && writeAt == at) {
            operations++
            action(bytes.copyOf(bytes.size / HALF))
            if (crash) throw Crash()
            throw IOException("Partial write")
        }
        perform { action(bytes) }
    }

    private companion object {
        const val ZERO = 0
        const val HALF = 2
    }
}
