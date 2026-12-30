package studio.ui.phone.plugin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ir.AssetRef
import studio.script.model.pack.TitlePack
import studio.ui.kit.components.Avatar

/** The faces and papers of a title for a screen that is no chat. Without [images] an initial stands for a face. */
@Stable
public class TitlePictures(
    private val title: TitlePack,
    private val images: PhotoSlot?,
) {
    /** Whoever the phone shows under this name. A masked number has no face. */
    public fun named(name: String): Contact =
        title.cast.contacts.firstOrNull { it.name == name && it.kind != ContactKind.UNKNOWN_NUMBER }
            ?: Contact(ContactId(NOBODY), name, kind = ContactKind.UNKNOWN_NUMBER)

    @Composable
    public fun Face(
        contact: Contact,
        size: Dp,
        modifier: Modifier = Modifier,
    ) {
        Avatar(contact, size, modifier) { id ->
            val asset = asset(id) ?: return@Avatar
            Picture(asset, DpSize(size, size), Modifier.fillMaxSize())
        }
    }

    internal fun asset(id: AssetId): AssetRef? {
        val hash = title.assets[id.value]
        return if (hash.isNullOrBlank()) null else AssetRef(id.value, "image", false, hash = hash)
    }

    /** Draws nothing until the picture is there, so the caller keeps the place. */
    @Composable
    public fun Picture(
        asset: AssetRef,
        size: DpSize,
        modifier: Modifier = Modifier.size(size),
        description: String? = null,
    ) {
        val pixels = with(LocalDensity.current) { IntSize(size.width.roundToPx(), size.height.roundToPx()) }
        val slot = images ?: return
        slot.Image(PhoneImage(asset), slot.thumbnailSize(pixels) ?: return, modifier, description)
    }

    private companion object {
        const val NOBODY = "nobody"
    }
}
