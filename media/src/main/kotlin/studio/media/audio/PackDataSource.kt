package studio.media.audio

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import studio.media.image.PackFetcher
import studio.media.image.PackKey
import studio.media.image.PackRead
import java.io.EOFException
import java.io.IOException
import java.io.InputStream

/** A fresh pack stream for each Media3 range. No URI is ever passed to a network or filesystem source. */
@UnstableApi
internal class PackDataSource private constructor(
    private val fetcher: PackFetcher,
    private val assetLength: (PackKey, InputStream) -> Long?,
) : BaseDataSource(false) {
    // AssetPackSource verifies available() against the selected index entry on the very stream returned.
    constructor(assets: ClipAssets) : this(assets.fetcher, { _, stream -> stream.available().toLong() })

    constructor(fetcher: PackFetcher, length: (PackKey) -> Long?) : this(fetcher, { key, _ -> length(key) })

    private var stream: InputStream? = null
    private var openedUri: Uri? = null
    private var remaining = EMPTY
    private var knownLength = false

    override fun getUri(): Uri? = openedUri

    override fun open(dataSpec: DataSpec): Long {
        close()
        transferInitializing(dataSpec)
        val address = dataSpec.uri.toString()
        val key = PackKey.parse(address) ?: throw IOException("Invalid pack key")
        val result = fetcher.open(address) as? PackRead.Open ?: throw IOException("Clip unavailable")
        val length: Long?
        var positioned = false
        try {
            length = assetLength(key, result.stream)?.takeIf { it >= EMPTY }
            if (length != null && dataSpec.position > length) throw EOFException()
            advance(result.stream, dataSpec.position)
            positioned = true
        } finally {
            if (!positioned) result.stream.close()
        }
        val requested = dataSpec.length
        val bounded = requested != C.LENGTH_UNSET.toLong()
        val available = length?.minus(dataSpec.position)
        remaining =
            when {
                available == null -> requested
                bounded -> minOf(available, requested)
                else -> available
            }
        knownLength = length != null
        stream = result.stream
        openedUri = dataSpec.uri
        transferStarted(dataSpec)
        // Media3 reports the requested range for a bounded open, even when reads end sooner.
        return if (bounded) requested else remaining
    }

    private fun advance(
        source: InputStream,
        position: Long,
    ) {
        var pending = position
        while (pending > EMPTY) {
            // A file stream may skip past EOF. Prove the final byte exists before reporting success.
            val skipped = source.skip(pending.dec())
            if (skipped < EMPTY || skipped >= pending) throw EOFException()
            pending -= skipped
            if (source.read() == C.RESULT_END_OF_INPUT) throw EOFException()
            pending--
        }
    }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        if (length == ZERO) return ZERO
        if (remaining == EMPTY) return C.RESULT_END_OF_INPUT
        val input = stream ?: throw IOException("Clip closed")
        val allowed = if (remaining < EMPTY) length else minOf(remaining, length.toLong()).toInt()
        val count = input.read(buffer, offset, allowed)
        if (count == C.RESULT_END_OF_INPUT) {
            if (knownLength && remaining > EMPTY) throw EOFException()
            remaining = EMPTY
            return C.RESULT_END_OF_INPUT
        }
        if (remaining > EMPTY) remaining -= count
        bytesTransferred(count)
        return count
    }

    override fun close() {
        val active = stream ?: return
        stream = null
        openedUri = null
        remaining = EMPTY
        try {
            active.close()
        } finally {
            transferEnded()
        }
    }

    private companion object {
        const val EMPTY = 0L
        const val ZERO = 0
    }
}
