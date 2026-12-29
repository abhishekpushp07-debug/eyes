package studio.app.book3

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.withContext
import studio.app.openVerifiedMedia
import studio.engine.session.PackSource
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.script.model.pack.TitlePack
import studio.surfaces.bench.BenchPictures
import java.io.IOException
import java.io.InputStream
import kotlin.coroutines.CoroutineContext

/** The files behind a bench. Only what the title has on its list is opened, and only as it was when the title was built. */
internal class BenchFiles(
    private val title: TitlePack,
    private val packs: PackSource?,
    private val background: CoroutineContext,
) : BenchPictures {
    fun open(file: AssetId): InputStream? {
        val digest = title.assets[file.value] ?: return null
        val hash = runCatching { ContentHash(digest) }.getOrNull() ?: return null
        return packs?.openVerifiedMedia(title.manifest.id, file, hash)?.getOrNull()
    }

    override suspend fun piece(
        picture: AssetId,
        rows: IntRange,
        shrink: Int,
    ): ImageBitmap? =
        withContext(background) {
            try {
                open(picture)?.use { it.rows(rows, shrink) }?.asImageBitmap()
            } catch (_: IOException) {
                null
            }
        }
}

/** These rows and no others, so that a long recording never lies in memory as a whole picture. */
internal fun InputStream.rows(
    rows: IntRange,
    shrink: Int,
): Bitmap? {
    val source = decoder() ?: return null
    try {
        val part = Rect(LEFT, rows.first * ROW, source.width, rows.last * ROW + ROW)
        if (part.bottom > source.height) return null
        val read = source.decodeRegion(part, BitmapFactory.Options().apply { inSampleSize = shrink }) ?: return null
        return read.extractAlpha().also { read.recycle() }
    } finally {
        source.recycle()
    }
}

@Suppress("DEPRECATION")
private fun InputStream.decoder(): BitmapRegionDecoder? = BitmapRegionDecoder.newInstance(this, false)

private const val LEFT = 0
private const val ROW = 128
