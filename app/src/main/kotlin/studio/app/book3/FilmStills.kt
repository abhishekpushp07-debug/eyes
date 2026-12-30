package studio.app.book3

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.withContext
import studio.kernel.AssetId
import java.io.IOException
import kotlin.coroutines.CoroutineContext

/**
 * The posters, strips and empty views of films, each in the size of its file. The other pictures of the app are brought
 * to the size of the window, and the stills of a strip would then no longer begin on whole pixels.
 */
internal class FilmStills(
    private val files: BenchFiles,
    private val background: CoroutineContext,
) {
    /** Null until it is there, and for ever when the title has none by this name. Gone with the page that asked. */
    @Composable
    fun picture(name: String): ImageBitmap? {
        val still by produceState<ImageBitmap?>(null, name) { value = read(AssetId(name)) }
        return still
    }

    suspend fun read(name: AssetId): ImageBitmap? =
        withContext(background) {
            val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.HARDWARE }
            try {
                files.open(name)?.use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
            } catch (_: IOException) {
                null
            }
        }
}
