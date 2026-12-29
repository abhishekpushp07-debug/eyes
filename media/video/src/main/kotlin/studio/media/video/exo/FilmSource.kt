package studio.media.video.exo

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import studio.media.video.host.rules.FilmBytes
import java.io.FileNotFoundException

private const val NETWORK = false

/** Hands the bytes of one film to the player, straight from where they lie. Never a network, never a path. */
@UnstableApi
internal class FilmSource(
    private val film: FilmBytes,
) : BaseDataSource(NETWORK) {
    private var opened: Uri? = null

    override fun getUri(): Uri? = opened

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        val left = film.open(dataSpec.position, dataSpec.length) ?: throw FileNotFoundException()
        opened = dataSpec.uri
        transferStarted(dataSpec)
        return left
    }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int = film.read(buffer, offset, length).also { if (it != C.RESULT_END_OF_INPUT) bytesTransferred(it) }

    override fun close() {
        val was = opened
        opened = null
        film.close()
        if (was != null) transferEnded()
    }
}
