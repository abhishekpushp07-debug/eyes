package studio.engine.place

import studio.engine.session.SessionState
import studio.script.model.ir.FileDirectory
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.SpotOpens

/** The words behind a thing, for this player and now. Null while there is nothing for him to read, see [Places.opens]. */
public fun Places.slip(
    state: SessionState,
    place: PlaceRef,
    spot: String,
    files: FileDirectory? = null,
): Places.Slip? =
    when (val link = opens(state, place, spot, files)) {
        is SpotOpens.Note -> {
            Places.Slip(null, link.text)
        }

        is SpotOpens.Pin -> {
            val pins =
                state.view.pack
                    ?.pins
                    .orEmpty()
            pins.find { it.id == link.id }?.let { Places.Slip(it.title, it.description.ifBlank { null }) }
        }

        is SpotOpens.File -> {
            val shown = files?.files.orEmpty()
            shown.find { it.id == link.id }?.let { Places.Slip(it.details.name, null, link.id) }
        }

        null -> {
            null
        }
    }
