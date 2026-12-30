package studio.engine.place

import studio.engine.session.SessionState
import studio.kernel.AssetId
import studio.script.model.ir.FileDirectory
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.SpotOpens

/** What the player reads in the place when he touches a thing. With a [file] there is more to read elsewhere. */
public data class Slip(
    val title: String?,
    val text: String?,
    val file: AssetId? = null,
)

/** The words behind a thing, for this player and now. Null while there is nothing for him to read, see [Places.opens]. */
public fun Places.slip(
    state: SessionState,
    place: PlaceRef,
    spot: String,
    files: FileDirectory? = null,
): Slip? =
    when (val link = opens(state, place, spot, files)) {
        is SpotOpens.Note -> {
            Slip(null, link.text)
        }

        is SpotOpens.Pin -> {
            val pins =
                state.view.pack
                    ?.pins
                    .orEmpty()
            pins.find { it.id == link.id }?.let { Slip(it.title, it.description.ifBlank { null }) }
        }

        is SpotOpens.File -> {
            val shown = files?.files.orEmpty()
            shown.find { it.id == link.id }?.let { Slip(it.details.name, null, link.id) }
        }

        null -> {
            null
        }
    }
