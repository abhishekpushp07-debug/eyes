package studio.apps.photos

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import studio.apps.photos.bin.thrownAway
import studio.apps.photos.view.Clip
import studio.engine.query.GalleryView
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.script.model.words.P58Words

private const val ONE = 1

/** Every album, and the bin behind them, has its own rows, so that each keeps its own place. A closed album has none and says no more than its name. */
internal class AlbumShelf(
    val place: Place,
    val name: String,
    val rows: PhotoRows?,
) {
    val cover: Picture? get() = rows?.pictures?.firstOrNull()

    /** What the player counts in the grid is the number that stands here: a burst is one. */
    val count: String? get() = rows?.pictures?.ifEmpty { null }?.let { "${it.size}" }

    fun spoken(words: Lexicon): String {
        if (rows == null) return words.text(P58Words.SHUT, "name" to name)
        val count = count ?: return name
        val key = if (count == "$ONE") P58Words.COUNT_ONE else P58Words.COUNT
        return words.text(key, "name" to name, "count" to count)
    }
}

/** One phone's pictures at one moment of the story, ready for the screen. */
internal class Gallery(
    view: GalleryView,
    clips: Map<AssetId, Clip> = emptyMap(),
) {
    val newest: PhotoRows
    val albums: ImmutableList<AlbumShelf>
    val bin: PhotoRows
    private val ids: Set<String>

    init {
        fun of(held: List<GalleryView.Picture>) = held.map { Picture(it.with(clips), clips[it.cover.asset]) }
        val pictures = of(view.pictures)
        bin = thrownAway(of(view.bin))
        val inside = pictures.groupBy { it.held.album }
        newest = PhotoRows(pictures)
        albums =
            view.albums
                .map {
                    AlbumShelf(
                        Place.Album(it.id),
                        it.name,
                        if (it.locked) null else PhotoRows(inside[it.id].orEmpty()),
                    )
                }.toImmutableList()
        ids = view.albums.filterNot { it.locked }.mapTo(mutableSetOf()) { it.id }
    }

    fun rows(place: Place): PhotoRows? =
        when (place) {
            Place.Newest -> newest
            Place.Albums -> null
            Place.Bin -> bin
            is Place.Album -> albums.firstOrNull { it.place == place }?.rows
        }

    fun title(
        place: Place,
        words: Lexicon,
    ): String =
        when (place) {
            Place.Newest -> words.text(P58Words.TITLE)
            Place.Albums -> words.text(P58Words.ALBUMS)
            Place.Bin -> words.text(P58Words.DELETED)
            is Place.Album -> albums.firstOrNull { it.place == place }?.name.orEmpty()
        }

    fun admit(visit: Visit): Visit = visit.within(ids, rows(visit.place) ?: newest)
}

/** The picture of a film is its poster. */
private fun GalleryView.Picture.with(clips: Map<AssetId, Clip>): GalleryView.Picture {
    val clip = clips[cover.asset] ?: return this
    return copy(frames = persistentListOf(cover.copy(art = clip.film.poster)))
}
