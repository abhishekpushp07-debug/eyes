package studio.app.book3

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.withContext
import studio.app.openVerifiedMedia
import studio.app.readPackBytes
import studio.app.rememberRenderer
import studio.apps.evidence.objectviewer.LocalObjectAllowance
import studio.apps.evidence.objectviewer.LocalObjects3dEnabled
import studio.engine.session.PackSource
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.script.model.pack.TitlePack
import studio.script.model.scene.PlaceRef
import studio.surfaces.place.PlaceMedia
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import kotlin.coroutines.CoroutineContext

/** The law for one place with all its files, so no file of it can be larger. */
private const val PLACE_BYTES = 3_000_000
private const val OFF = 0

/** The model and the pictures of the places of one title. Nothing is read before the player opens one. */
internal class PlaceFiles(
    private val title: TitlePack,
    private val packs: PackSource,
    private val background: CoroutineContext,
) {
    fun has(asset: AssetId): Boolean = asset.value in title.assets

    fun model(asset: AssetId): ByteArray = requireNotNull(read(asset))

    suspend fun picture(asset: AssetId): ImageBitmap? =
        withContext(background) {
            read(asset)?.let { BitmapFactory.decodeByteArray(it, OFF, it.size) }?.asImageBitmap()
        }

    /** Null for a file that is missing, torn or not the one the title was signed with. */
    private fun read(asset: AssetId): ByteArray? =
        try {
            title.assets[asset.value]
                ?.let { packs.openVerifiedMedia(title.manifest.id, asset, ContentHash(it)).getOrNull() }
                ?.readPackBytes(PLACE_BYTES)
        } catch (_: IllegalArgumentException) {
            null
        }
}

/** A phone that shall not draw the model turns the baked picture instead. Nobody is told. */
@Composable
internal fun PlaceFiles?.media(place: PlaceRef): PlaceMedia {
    val files = this
    val strong = LocalDeviceTier.current != DeviceTier.LOW && LocalObjectAllowance.current > OFF
    val turns = strong && LocalObjects3dEnabled.current && files?.has(place.id) == true
    val scene = if (turns) rememberRenderer(place.id, files::model) else null
    return remember(files, scene) { PlaceMedia(scene) { files?.picture(it) } }
}
