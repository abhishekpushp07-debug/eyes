package studio.apps.photos

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import studio.engine.query.GalleryView
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.script.model.words.P58Words

private const val ONE = 1

/** Every album has its own rows, so that each keeps its own place. A closed album has none and says no more than its name. */
internal class AlbumShelf(
    val id: String,
    val name: String,
    val rows: PhotoRows?,
) {
    val cover: Picture? get() = rows?.pictures?.firstOrNull()

    /** What the player counts in the grid is the number that stands here: a burst is one. */
    val count: String? get() = rows?.let { "${it.pictures.size}" }

    fun spoken(words: Lexicon): String {
        val count = count ?: return words.text(P58Words.SHUT, "name" to name)
        val key = if (count == "$ONE") P58Words.COUNT_ONE else P58Words.COUNT
        return words.text(key, "name" to name, "count" to count)
    }
}

/** One phone's pictures at one moment of the story, ready for the screen. */
internal class Gallery(
    view: GalleryView,
    seconds: (AssetId) -> Int? = { null },
) {
    val newest: PhotoRows
    val albums: ImmutableList<AlbumShelf>
    private val ids: Set<String>

    init {
        val pictures = view.pictures.map { Picture(it, seconds(it.cover.asset)) }
        val inside = pictures.groupBy { it.held.album }
        newest = PhotoRows(pictures)
        albums =
            view.albums
                .map { AlbumShelf(it.id, it.name, if (it.locked) null else PhotoRows(inside[it.id].orEmpty())) }
                .toImmutableList()
        ids = albums.filter { it.rows != null }.mapTo(mutableSetOf(), AlbumShelf::id)
    }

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
