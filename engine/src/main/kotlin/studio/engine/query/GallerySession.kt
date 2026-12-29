package studio.engine.query

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.mapNotNull
import studio.engine.phone.PhoneContents
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhotoTable

/** The pictures of the phone in the player's hand, read again only when they can have changed. Collect it away from the screen. */
public fun TitleSession.galleries(title: TitlePack): Flow<GalleryView> =
    state.eachChangeOfPictures { it.gallery(title) }

/** Typing dots, a pace and a look move no picture: the frame keeps its view, and only another view is read. */
internal fun <T : Any> Flow<SessionState>.eachChangeOfPictures(read: (SessionState) -> T?): Flow<T> =
    distinctUntilChangedBy { it.view }.mapNotNull(read)

internal fun SessionState.gallery(title: TitlePack): GalleryView? {
    val pack = view.pack ?: return null
    val phone = Phones.inHand(this)?.phone ?: PhotoTable.ONLY_PHONE
    return GalleryPictures(PhoneContents(title, this, phone, files = null), pack).view()
}
