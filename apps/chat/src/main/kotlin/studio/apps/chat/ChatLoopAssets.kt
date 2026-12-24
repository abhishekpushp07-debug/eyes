package studio.apps.chat

import kotlinx.coroutines.CoroutineDispatcher
import studio.script.model.ir.AssetRef

/** Optional capability of the installed photo slot. Only a revealed attachment may request its own bytes. */
public interface ChatLoopAssets {
    public val loopWorker: CoroutineDispatcher

    /** Call on loopWorker. Reject missing, oversized or replaced content before decoding. */
    public fun readLoop(asset: AssetRef): ByteArray?

    /** Charge the active frame pair against the same cache budget as static images. */
    public fun reserveLoop(bytes: Long): Boolean

    public fun releaseLoop(bytes: Long)
}
