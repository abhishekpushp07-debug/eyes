package studio.engine.phone

import studio.engine.director.RevealedWorld
import studio.engine.query.ChatPicture
import studio.engine.query.chatPictures
import studio.engine.session.SessionState
import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.ExamTable
import studio.script.model.story.LockDef.Door
import studio.script.model.story.PhonesTable
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.PhotoTable.Shelf
import studio.script.model.story.thing

/**
 * What lies on one phone, as far as the story has come. [files] are the revealed ones.
 */
internal class PhoneContents(
    val title: TitlePack,
    val frame: SessionState,
    val phone: PhoneId,
    private val files: FileDirectory?,
) {
    val pack: EpisodePack? = frame.view.pack
    private val shut = frame.shutDoors()

    /** Nobody has opened this phone yet, so it gives out nothing at all. */
    val locked: Boolean = Door.Phone(phone) in shut

    val table: PhotoTable? = pack?.let(PhotoTable.TABLE::of)

    /** A title without a table of phones is one phone, and every conversation lies there. */
    val threads: Collection<ThreadId> =
        PhonesTable.TABLE.of(title).let { phones ->
            if (phones != null) phones.device(phone)?.threads.orEmpty() else frame.conversations()
        }

    val pictures: List<ChatPicture> by lazy { frame.view.chatPictures(threads) }

    /** Photos of this phone with the row that brought each, without those whose days are over. */
    fun photos(): List<Shelved> = shelved().filter { it.shelf != Shelf.Gone }

    /** The same with those whose days in the bin are over. */
    fun shelved(): List<Shelved> =
        table?.photos.orEmpty().mapNotNull { photo ->
            if (photo.phone != phone) return@mapNotNull null
            val brought = photo.after?.let { frame.view.playedAt(it) ?: return@mapNotNull null }
            val shelf = table?.shelf(photo, frame.view.storyClock)
            shelf?.let { Shelved(photo, it, brought) }
        }

    private val minutes = mutableMapOf<Int, StoryInstant?>()

    /** Many pictures may come with one row. */
    fun minuteOf(row: Int): StoryInstant? = minutes.getOrPut(row) { frame.view.minuteOf(row) }

    fun closed(album: String): Boolean = Door.Album(album) in shut

    /** Whether the player can reach this thing here and now. */
    fun holds(thing: Target): Boolean =
        when (thing) {
            is Target.Thread -> thing.id in threads && frame.view.items(OpContext.InThread(thing.id)).isNotEmpty()
            is Target.File -> holdsFile(thing.id) || holdsPicture(thing.id)
            else -> false
        }

    private val examination: Examination? by lazy { frame.examination(title, frame.looks) }

    /** Which time in this episode it is that he examines this phone. It lasts until he gives it back, also after the end. */
    val visit: Phones.Hand?
        get() = Phones.inHand(frame)?.takeIf { it.phone == phone && pack?.let(ExamTable.TABLE::of)?.of(phone) != null }

    /**
     * Whether it lies open to him for nothing: whatever is on his own phone, and on one he examines only what he has
     * opened there, because everything else still costs him minutes.
     */
    fun opens(target: Target): Boolean {
        val thing = target.thing() ?: return false
        return holds(thing) && (examination == null || frame.lookAt(thing) in frame.looks)
    }

    fun openPapers(): List<FileDef> = files?.files.orEmpty().filter { opens(Target.File(it.id)) }

    /** An old conversation lies among the papers. */
    fun opensChat(id: ThreadId): Boolean =
        opens(Target.Thread(id)) || openPapers().any { (it.source as? FileContent.OldChat)?.id == id }

    private fun holdsFile(id: AssetId): Boolean =
        files?.files.orEmpty().any { it.id == id && Door.Folder(it.details.folder) !in shut }

    private fun holdsPicture(id: AssetId): Boolean =
        photos().any { it.photo.asset == id && it.photo.album?.let(::closed) != true } ||
            pictures.any { it.asset == id }

    class Shelved(
        val photo: Photo,
        val shelf: Shelf,
        /** The row that added it. Null: it was there before the episode began. */
        val row: Int?,
    )
}

private fun SessionState.conversations(): List<ThreadId> =
    view.raw.cast.threads
        .filter { it.kind != ThreadKind.ARCHIVE }
        .map { it.id }

/** Rows are numbered across all conversations and scenes, so the row may stand in any of them. */
private fun RevealedWorld.minuteOf(row: Int): StoryInstant? =
    (raw.threads.keys.map(OpContext::InThread) + raw.timelines.keys).firstNotNullOfOrNull { place ->
        val items = items(place)
        items.getOrNull(items.binarySearchBy(row) { it.seq })?.at
    }
