package studio.script.model.ir

import kotlinx.serialization.Serializable
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList

/** Player-facing visual binding only. Author guidance stays in the guarded development field. */
@Serializable
@ConsistentCopyVisibility
public data class PictureMetadata private constructor(
    val alt: String?,
    @Serializable(with = FrozenListSerializer::class)
    val regions: List<ImageRegion>,
) {
    public constructor(
        alt: String?,
        regions: Collection<ImageRegion>,
    ) : this(alt, regions.frozenList())

    internal fun valid(): Boolean {
        val ids = mutableSetOf<String>()
        return regions.all { it.valid() && ids.add(it.id) }
    }
}

@Serializable
@ConsistentCopyVisibility
public data class ImageRegion private constructor(
    val id: String,
    val shape: String,
    @Serializable(with = FrozenListSerializer::class)
    val coords: List<Double>,
    val altLabel: String?,
) {
    public constructor(
        id: String,
        shape: String,
        coords: Collection<Double>,
        altLabel: String?,
    ) : this(id, shape, coords.frozenList(), altLabel)

    internal fun valid(): Boolean {
        if (id.isBlank() || coords.any { it !in ZERO..ONE }) return false
        return when (shape) {
            "rect" -> coords.size == RECT && rectangle()
            "circle" -> coords.size == CIRCLE && circle()
            "polygon" -> coords.size >= TRIANGLE && coords.size % PAIR == EVEN
            else -> false
        }
    }

    private fun rectangle(): Boolean {
        val (x, y, width, height) = coords
        return width > ZERO && height > ZERO && x + width <= ONE && y + height <= ONE
    }

    private fun circle(): Boolean {
        val (x, y, radius) = coords
        return radius > ZERO && minOf(x, y) >= radius && maxOf(x, y) + radius <= ONE
    }

    public companion object {
        private const val ZERO = 0.0
        private const val ONE = 1.0
        private const val EVEN = 0
        private const val PAIR = 2
        private const val CIRCLE = 3
        private const val RECT = 4
        private const val TRIANGLE = 6
    }
}
