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
internal class PackDataSource(
    private val fetcher: PackFetcher,
    private val assetLength: (PackKey) -> Long?,
) : BaseDataSource(false) {
    private var stream: InputStream? = null
    private var openedUri: Uri? = null
    private var remaining = EMPTY

    override fun getUri(): Uri? = openedUri

    override fun open(dataSpec: DataSpec): Long {
        close()
        transferInitializing(dataSpec)
        val address = dataSpec.uri.toString()
        val key = PackKey.parse(address) ?: throw IOException("Invalid pack key")
        val length = assetLength(key)?.takeIf { it >= EMPTY }
        if (length != null && dataSpec.position > length) throw EOFException()
        val result = fetcher.open(address) as? PackRead.Open ?: throw IOException("Clip unavailable")
        var positioned = false
        try {
            advance(result.stream, dataSpec.position)
            positioned = true
        } finally {
            if (!positioned) result.stream.close()
        }
        remaining =
            when {
                dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
                length != null -> length - dataSpec.position
                else -> C.LENGTH_UNSET.toLong()
            }
        stream = result.stream
        openedUri = dataSpec.uri
        transferStarted(dataSpec)
        return remaining
    }

    private fun advance(
        source: InputStream,
        position: Long,
    ) {
        var pending = position
        while (pending > EMPTY) {
            val skipped = source.skip(pending)
            if (skipped > EMPTY) {
                pending -= skipped
            } else {
                if (source.read() == C.RESULT_END_OF_INPUT) throw EOFException()
                pending--
            }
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
            if (remaining > EMPTY) throw EOFException()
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
