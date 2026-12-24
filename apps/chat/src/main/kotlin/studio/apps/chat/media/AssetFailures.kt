package studio.apps.chat.media

import studio.kernel.AssetId
import studio.kernel.Log
import java.io.IOException
import java.util.concurrent.CancellationException

internal enum class AssetFault { MISSING, EMPTY, TRUNCATED, TYPE, CORRUPT, UNREADABLE }

internal enum class AssetFormat { WEBP, OGG }

internal data class AttachmentRequest<Size : Any>(
    val assetId: AssetId,
    val kind: String,
    val format: AssetFormat,
    val reserved: Size,
)

internal sealed interface AssetResult<out T, out Size> {
    data class Loaded<T>(
        val value: T,
    ) : AssetResult<T, Nothing>

    data class Unavailable<Size>(
        val kind: String,
        val reserved: Size,
        val reason: AssetFault,
    ) : AssetResult<Nothing, Size> {
        val expandTranscript: Boolean get() = kind == "voice"
    }
}

/** One per title session. Failure keys contain no sender, filename, exception text or other story data. */
internal class AssetFailures(
    private val diagnostic: (AssetId, AssetFault) -> Unit = { id, reason ->
        Log.d("MediaAsset") {
            val label = AssetId.of(id.value).getOrNull()?.value ?: "invalid-id"
            "$label ${reason.name}"
        }
    },
) {
    private val failed = mutableMapOf<AssetId, AssetFault>()
    val count: Int get() = synchronized(failed) { failed.size }

    fun known(id: AssetId): AssetFault? = synchronized(failed) { failed[id] }

    /** Streaming players can fail after their controls are already on screen. */
    fun record(
        id: AssetId,
        reason: AssetFault,
    ): AssetFault {
        val prior = synchronized(failed) { failed.putIfAbsent(id, reason) }
        if (prior == null) diagnostic(id, reason)
        return prior ?: reason
    }

    fun <Size : Any> unavailable(
        request: AttachmentRequest<Size>,
        reason: AssetFault,
    ): AssetResult.Unavailable<Size> =
        AssetResult.Unavailable(request.kind, request.reserved, record(request.assetId, reason))

    /** For already bounded buffers. Streaming decoders report errors through unavailable directly. */
    fun <T : Any, Size : Any> load(
        request: AttachmentRequest<Size>,
        read: () -> ByteArray?,
        decode: (ByteArray) -> T?,
    ): AssetResult<T, Size> {
        val prior = known(request.assetId)
        if (prior != null) return unavailable(request, prior)
        return try {
            val bytes = read() ?: return unavailable(request, AssetFault.MISSING)
            val fault = headerFault(bytes, request.format)
            if (fault != null) return unavailable(request, fault)
            val value = decode(bytes) ?: return unavailable(request, AssetFault.CORRUPT)
            AssetResult.Loaded(value)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            unavailable(request, AssetFault.UNREADABLE)
        } catch (_: SecurityException) {
            unavailable(request, AssetFault.UNREADABLE)
        } catch (_: RuntimeException) {
            unavailable(request, AssetFault.CORRUPT)
        }
    }

    private fun headerFault(
        bytes: ByteArray,
        format: AssetFormat,
    ): AssetFault? {
        if (bytes.isEmpty()) return AssetFault.EMPTY
        if (bytes.size < HEADER) return AssetFault.TRUNCATED
        val webp = bytes.matches(START, "RIFF") && bytes.matches(WEBP_OFFSET, "WEBP")
        val ogg = bytes.matches(START, "OggS")
        val actual =
            when {
                webp -> AssetFormat.WEBP
                ogg -> AssetFormat.OGG
                else -> return AssetFault.CORRUPT
            }
        return if (format == actual) null else AssetFault.TYPE
    }

    private fun ByteArray.matches(
        offset: Int,
        magic: String,
    ): Boolean = magic.indices.all { this[offset + it].toInt() == magic[it].code }

    private companion object {
        const val START = 0
        const val HEADER = 12
        const val WEBP_OFFSET = 8
    }
}
