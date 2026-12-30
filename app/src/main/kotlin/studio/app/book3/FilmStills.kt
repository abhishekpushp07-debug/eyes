package studio.app.book3

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.withContext
import studio.kernel.AssetId
import kotlin.coroutines.CoroutineContext

/**
 * The posters, strips and empty views of films, each in the size of its file. The other pictures of the app are brought
 * to the size of the window, and the stills of a strip would then no longer begin on whole pixels.
 */
internal class FilmStills(
    private val files: BenchFiles,
    private val background: CoroutineContext,
) {
    /** A film opens on the picture that he touched, so the last ones stay for a moment longer than their pages. */
    private val last =
        object : LruCache<String, ImageBitmap>(ROOM) {
            override fun sizeOf(
                key: String,
                value: ImageBitmap,
            ): Int = value.asAndroidBitmap().allocationByteCount
        }

    /** Null until it is there, and for ever when the title has none by this name. */
    @Composable
    fun picture(name: String): ImageBitmap? {
        val still by produceState(last[name], name) {
            value = last[name] ?: read(AssetId(name))?.also { last.put(name, it) }
        }
        return still
    }

    suspend fun read(name: AssetId): ImageBitmap? =
        withContext(background) {
            val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.HARDWARE }
            files.open(name)?.use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
        }
}

/** Bytes: the posters of a conversation and one strip. */
private const val ROOM = 16 shl 20
