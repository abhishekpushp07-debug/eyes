package studio.engine.query

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.phone.PhoneContents
import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.PhotoTable.Shelf
import studio.script.model.story.PictureFacts

/** Reads the table of photos and the messages of one phone into one list. A picture that both know is one picture. */
internal class GalleryPictures(
    private val contents: PhoneContents,
    private val pack: EpisodePack,
) {
    private val arts =
        pack.header.assetRefs
            .filter { it.kind == IMAGE }
            .associateBy { it.id }
    private val sent = contents.pictures.sortedBy { it.message.seq }.groupBy { it.art.id }

    /** Behind the lock of the phone itself nothing is known, not even what it does not show. */
    fun view(): GalleryView =
        if (contents.locked) {
            GalleryView(contents.phone, persistentListOf(), persistentListOf(), persistentListOf())
        } else {
            unlocked()
        }

    private fun unlocked(): GalleryView {
        // What the phone has forgotten does not come back because a message brought it once.
        val listed = contents.shelved().mapTo(mutableSetOf()) { it.photo.asset.value }
        val kept =
            contents
                .photos()
                .groupBy { it.press }
                .values
                .map(::kept)
        val received = sent.filterKeys { it !in listed }.values.map(::received)
        val (thrown, there) =
            (kept + received)
                .sortedWith(newest)
                .map(Placed::picture)
                .partition { it.daysLeft != null }
        return GalleryView(
            contents.phone,
            there.unlocked(),
            albums(there).toPersistentList(),
            thrown.unlocked(),
            contents.visit,
        )
    }

    private fun List<GalleryView.Picture>.unlocked() =
        filterNot { it.album?.let(contents::closed) == true }.toPersistentList()

    private val PhoneContents.Shelved.press: Any get() = photo.burst?.let { it to (shelf is Shelf.Bin) } ?: photo.asset

    private fun kept(burst: List<PhoneContents.Shelved>): Placed {
        val first = burst.first()
        val bringers = burst.flatMap { sent[it.photo.asset.value].orEmpty() }
        val frames = burst.map { frame(it.photo.asset) }
        val row = first.row ?: bringers.firstOrNull()?.message?.seq
        val made = frames.mapNotNull { it.facts.made }.maxOrNull()
        val shelf = first.shelf as? Shelf.Bin
        return picture(frames, first.photo.kind, bringers, made ?: row?.let(contents::minuteOf))
            .let { Placed(it.copy(album = first.photo.album, daysLeft = shelf?.daysLeft), row) }
    }

    private fun received(copies: List<ChatPicture>): Placed {
        val first = copies.first()
        val frame = GalleryView.Frame(first.asset, first.art, pack.pictureFacts(first.art, first.message.at))
        return Placed(
            picture(listOf(frame), first.kind, copies, frame.facts.made ?: first.message.at),
            first.message.seq,
        )
    }

    private fun frame(asset: AssetId): GalleryView.Frame {
        val bringer = sent[asset.value]?.firstOrNull()
        val art = bringer?.art ?: arts[asset.value]
        val facts =
            art?.let { pack.pictureFacts(it, bringer?.message?.at) }
                ?: PhotoTable.TABLE
                    .of(pack)
                    ?.facts
                    ?.get(asset)
                ?: PictureFacts()
        return GalleryView.Frame(asset, art, facts)
    }

    private fun picture(
        frames: List<GalleryView.Frame>,
        kind: Photo.Kind,
        messages: List<ChatPicture>,
        at: StoryInstant?,
    ): GalleryView.Picture {
        val senders = messages.map { GalleryView.Sender(it.message.from, it.thread, it.message.seq) }
        return GalleryView.Picture(frames.toPersistentList(), kind, null, senders.toPersistentList(), at, null)
    }

    private fun albums(there: List<GalleryView.Picture>): List<GalleryView.Album> {
        val inside = there.groupBy { it.album }
        return contents.table?.albums.orEmpty().filter { it.phone == contents.phone }.mapNotNull { album ->
            val held = inside[album.id] ?: return@mapNotNull null
            val shut = contents.closed(album.id)
            GalleryView.Album(
                album.id,
                album.name,
                if (shut) null else held.size,
                held.first().cover.takeUnless { shut },
            )
        }
    }

    private class Placed(
        val picture: GalleryView.Picture,
        val row: Int?,
    )

    private companion object {
        const val IMAGE = "image"

        /** Whoever has no minute at all lies at the end, in the order of the table. */
        val newest: Comparator<Placed> =
            compareByDescending<Placed, StoryInstant?>(nullsFirst()) { it.picture.at }
                .thenByDescending(nullsFirst()) { it.row }
    }
}
