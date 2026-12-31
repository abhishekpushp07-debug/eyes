package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import studio.engine.phone.PhoneContents
import studio.engine.phone.Phones
import studio.engine.phone.phone
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.PictureFacts

/** The photos of one phone, as far as the story has come. Nothing here tells of a picture that is still to come. */
public data class GalleryView(
    val phone: PhoneId,
    /** Newest first. */
    val pictures: PersistentList<Picture>,
    /** In the writer's order, and only those that hold something. */
    val albums: PersistentList<Album>,
    /** What was thrown away and is still kept. */
    val bin: PersistentList<Picture>,
    /** The visit of an examined phone. What lay open in it is not open in the next one. Null on every other phone. */
    val visit: Phones.Hand? = null,
) {
    /** One press of the shutter. A burst has several frames, everything else has one. */
    @Suppress("LongParameterList")
    public data class Picture(
        val frames: PersistentList<Frame>,
        val kind: Photo.Kind,
        val album: String?,
        /** Every message that brought it, the first one first. Empty: it was made or kept on this phone. */
        val senders: PersistentList<Sender>,
        /** The day it lies under: when it was made, or else when it came. Null: nobody knows. */
        val at: StoryInstant?,
        /** Whole days until the phone forgets it. Zero is the last day. Null outside the bin. */
        val daysLeft: Int?,
    ) {
        public val cover: Frame get() = frames.first()
    }

    /** [art] is what can be drawn. Null: this pack has no file for it. */
    public data class Frame(
        val asset: AssetId,
        val art: AssetRef?,
        val facts: PictureFacts,
    )

    public data class Sender(
        val from: ContactId,
        val thread: ThreadId,
        val seq: Int,
    )

    /** A locked album has a name, and nothing more is said about it: its count and cover are null. */
    public data class Album(
        val id: String,
        val name: String,
        val count: Int?,
        val cover: Frame?,
    ) {
        public val locked: Boolean get() = count == null
    }
}

/**
 * The photos of the phone in the player's hand, or null when [frame] is no longer the current one. It walks through every
 * photo and conversation of that phone, so a screen asks once for a frame and away from the main thread.
 */
public fun TitleSession.gallery(
    frame: SessionState,
    title: TitlePack,
): GalleryView? {
    val pack = frame.view.pack ?: return null
    val files = fileProjection(frame)?.visible
    return GalleryPictures(
        PhoneContents(title, frame, frame.phone, files),
        pack,
    ).view().takeIf { state.value === frame }
}

/**
 * What is known of a picture, the same in the photos app and in a message. The table of the episode knows best, then
 * the details at the message. When it was sent, the phone knows from the message that brought it.
 */
public fun EpisodePack.pictureFacts(
    picture: AssetRef,
    brought: StoryInstant?,
): PictureFacts {
    val stored =
        AssetId.of(picture.id).getOrNull()?.let {
            PhotoTable.TABLE
                .of(this)
                ?.facts
                ?.get(it)
        }
    val details = picture.details
    val facts =
        when {
            stored != null -> stored
            details == null -> PictureFacts()
            brought == null -> PictureFacts(device = details.device)
            else -> PictureFacts.of(details, brought)
        }
    return if (facts.sent == null) facts.copy(sent = brought) else facts
}
