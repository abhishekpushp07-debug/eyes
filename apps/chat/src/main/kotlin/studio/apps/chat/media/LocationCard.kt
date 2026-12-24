package studio.apps.chat.media

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.Hash
import studio.kernel.Rng

internal data class MapRoad(
    val start: ImagePoint,
    val end: ImagePoint,
)

@Immutable
internal sealed interface LocationTile {
    data class Supplied(
        val assetId: String,
    ) : LocationTile

    data class Abstract(
        val roads: PersistentList<MapRoad>,
        val blocks: PersistentList<PhotoBounds>,
    ) : LocationTile
}

/** A decorative, normalized tile with no geographic coordinates, geocoder or map provider. */
internal object LocationCard {
    private const val LEVELS = 1000
    private const val FAR_EDGE = 1f
    private const val NEAR_EDGE = 0f
    private const val PAIRS = 2
    private const val BLOCKS = 9
    private const val MIN_SIZE = 0.08f
    private const val VARIATION = 0.18f

    fun tile(
        label: String,
        image: String?,
    ): LocationTile {
        if (!image.isNullOrBlank()) return LocationTile.Supplied(image)
        var sequence = Rng(Hash.fnv1a64(label))

        fun draw(): Float {
            val (value, next) = sequence.nextInt(LEVELS)
            sequence = next
            return value.toFloat() / LEVELS
        }

        val roads =
            buildList {
                repeat(PAIRS) {
                    add(MapRoad(ImagePoint(draw(), NEAR_EDGE), ImagePoint(draw(), FAR_EDGE)))
                    add(MapRoad(ImagePoint(NEAR_EDGE, draw()), ImagePoint(FAR_EDGE, draw())))
                }
            }
        val blocks =
            List(BLOCKS) {
                val width = MIN_SIZE + draw() * VARIATION
                val height = MIN_SIZE + draw() * VARIATION
                PhotoBounds(draw() * (FAR_EDGE - width), draw() * (FAR_EDGE - height), width, height)
            }
        return LocationTile.Abstract(roads.toPersistentList(), blocks.toPersistentList())
    }
}
