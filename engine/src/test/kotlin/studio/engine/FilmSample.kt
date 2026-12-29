package studio.engine

import studio.kernel.AssetId
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmThing
import studio.script.model.story.ThingPlace

/** One film in which a cart moves, for every test that asks about films. */
@Suppress("MagicNumber") // Frames and places of an invented film.
internal fun film(id: String): FilmDef {
    val box = listOf(0.1, 0.1, 0.2, 0.2)
    val still = AssetId("$id-still")
    val cart = FilmThing("cart", "The cart", listOf(ThingPlace(10, box), ThingPlace(80, box)))
    return FilmDef(
        AssetId(id),
        FilmSize(100, 25, 640, 360),
        FilmStills(still, FilmStrip(still, 4, 2)),
        things = listOf(cart),
    )
}
