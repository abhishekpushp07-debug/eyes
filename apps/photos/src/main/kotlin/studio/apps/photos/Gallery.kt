package studio.apps.photos

import kotlinx.collections.immutable.ImmutableList
import studio.kernel.Lexicon
import studio.script.model.words.P58Words

private const val ONE = 1

/** Every album has its own rows, so that each keeps its own place. */
internal class AlbumShelf(
    val id: String,
    val name: String,
    val rows: PhotoRows,
) {
    /** What the player counts in the grid is the number that stands here: a burst is one. */
    val count: Int get() = rows.pictures.size
    val cover: Picture? get() = rows.pictures.firstOrNull()

    fun spoken(words: Lexicon): String {
        val key = if (count == ONE) P58Words.COUNT_ONE else P58Words.COUNT
        return words.text(key, "name" to name, "count" to "$count")
    }
}

/** One phone's pictures at one moment of the story, ready for the screen. */
internal class Gallery(
    val newest: PhotoRows,
    val albums: ImmutableList<AlbumShelf>,
) {
    private val ids = albums.map(AlbumShelf::id).toSet()

    fun rows(place: Place): PhotoRows? =
        when (place) {
            Place.Newest -> newest
            Place.Albums -> null
            is Place.Album -> albums.firstOrNull { it.id == place.id }?.rows
        }

    fun title(
        place: Place,
        words: Lexicon,
    ): String =
        when (place) {
            Place.Newest -> words.text(P58Words.TITLE)
            Place.Albums -> words.text(P58Words.ALBUMS)
            is Place.Album -> albums.firstOrNull { it.id == place.id }?.name.orEmpty()
        }

    fun admit(visit: Visit): Visit = visit.within(ids, rows(visit.place) ?: newest)
}
