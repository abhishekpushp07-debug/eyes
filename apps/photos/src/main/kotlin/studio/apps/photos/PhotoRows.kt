package studio.apps.photos

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import studio.kernel.Lexicon
import studio.kernel.StoryDate
import studio.script.model.ir.AssetRef
import studio.script.model.story.Photo
import studio.script.model.story.PictureFacts
import studio.script.model.words.P58Words

private const val SINGLE = 1
private const val TOP = 0
private const val COLUMNS = 3
private const val WIDE_COLUMNS = 4
private const val WIDE_DP = 600
private const val MINUTE = 60
private const val TWO_DIGITS = 2

/** One file with what it says about itself. */
internal data class Frame(
    val asset: AssetRef,
    val facts: PictureFacts,
)

/** A picture, a clip or a burst: whatever takes one place in the grid. [day] is the day it stands under. */
internal data class Picture(
    val key: String,
    val kind: Photo.Kind,
    val frames: ImmutableList<Frame>,
    val day: StoryDate? = null,
    val seconds: Int? = null,
) {
    val cover: Frame? get() = frames.firstOrNull()

    /** The few signs in the corner of a tile. A plain picture and a screenshot carry none: their shape is enough. */
    val badge: String?
        get() =
            when {
                frames.size > SINGLE -> "×${frames.size}"
                kind == Photo.Kind.CLIP -> seconds?.let(::length)
                else -> null
            }

    fun spoken(words: Lexicon): String {
        val picture = cover?.asset?.picture
        val said = picture?.alt?.ifBlank { null } ?: words.text(kind.word)
        val more = words.text(P58Words.BURST, "count" to "${frames.size}").takeIf { frames.size > SINGLE }
        return listOfNotNull(said, more ?: badge).joinToString()
    }
}

internal val Photo.Kind.word: String
    get() =
        when (this) {
            Photo.Kind.PHOTO -> P58Words.PHOTO
            Photo.Kind.SCREENSHOT -> P58Words.SCREENSHOT
            Photo.Kind.CLIP -> P58Words.CLIP
        }

internal fun length(seconds: Int): String =
    "${seconds / MINUTE}:${(seconds % MINUTE).toString().padStart(TWO_DIGITS, '0')}"

internal fun columns(widthDp: Float): Int = if (widthDp < WIDE_DP) COLUMNS else WIDE_COLUMNS

internal sealed interface GridRow {
    val key: String

    /** No date means that nobody recorded one. It is said like everything else that is missing. */
    data class Day(
        val date: StoryDate?,
    ) : GridRow {
        override val key = "day:$date"
    }

    data class Tile(
        val picture: Picture,
    ) : GridRow {
        override val key = "picture:${picture.key}"
    }
}

/** The line at the upper edge of the grid, and how many pixels of it are already gone. */
internal data class Spot(
    val key: String,
    val offset: Int,
    val index: Int,
)

/** The grid from top to bottom. A day has one heading, whatever order the pictures came in. */
internal class PhotoRows(
    all: List<Picture>,
) {
    val rows: ImmutableList<GridRow> =
        all
            .distinctBy(Picture::key)
            .groupBy(Picture::day)
            .flatMap { (day, pictures) -> listOf(GridRow.Day(day)) + pictures.map(GridRow::Tile) }
            .toImmutableList()

    /** The same order for turning the page, so that the neighbour in the grid is the neighbour in the viewer. */
    val pictures: ImmutableList<Picture> = rows.mapNotNull { (it as? GridRow.Tile)?.picture }.toImmutableList()
    private val places = rows.withIndex().associate { (index, row) -> row.key to index }
    private val pages = pictures.withIndex().associate { (index, picture) -> picture.key to index }

    fun page(picture: String): Int? = pages[picture]

    /** Pictures that arrived meanwhile stand above and push the row down. The player still finds it where he left it. */
    fun start(left: Spot?): Spot? {
        if (left == null || rows.isEmpty()) return null
        val index = places[left.key] ?: return left.copy(offset = TOP, index = left.index.coerceIn(rows.indices))
        return left.copy(index = index)
    }

    /** Null while the whole tile can be seen: a grid that moves although it need not loses the player. */
    fun bring(
        picture: String,
        whole: Collection<Any>,
    ): Int? = places["picture:$picture"]?.takeIf { rows[it].key !in whole }
}
