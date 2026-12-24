package studio.apps.chat.media

import studio.script.model.ir.ImageRegion
import studio.script.model.ir.PictureMetadata

private const val EVEN = 0
private const val X = 0
private const val Y = 1
private const val PAIR = 2
private const val CIRCLE = 3
private const val RECT = 4
private const val TRIANGLE = 6

/** The reader has validated the geometry. A disabled comparison never receives target labels. */
internal fun PictureMetadata.activeRegions(comparing: Boolean): List<PictureRegion> =
    if (comparing) regions.mapNotNull { it.forViewer() } else emptyList()

private fun ImageRegion.forViewer(): PictureRegion? {
    val values = coords.map(Double::toFloat)
    val outline =
        when {
            shape == "rect" && values.size == RECT -> {
                val (x, y, width, height) = values
                RegionShape.Rect(ImagePoint(x, y), ImagePoint(x + width, y + height))
            }

            shape == "circle" && values.size == CIRCLE -> {
                val (x, y, radius) = values
                RegionShape.Circle(ImagePoint(x, y), radius)
            }

            shape == "polygon" && values.size >= TRIANGLE && values.size % PAIR == EVEN -> {
                RegionShape.Polygon(values.chunked(PAIR) { ImagePoint(it[X], it[Y]) })
            }

            else -> {
                return null
            }
        }
    return PictureRegion(id, outline, altLabel)
}
