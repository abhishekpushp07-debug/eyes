package studio.apps.chat.media

import studio.apps.chat.ChatServices
import studio.apps.chat.chatPlayback
import studio.apps.chat.live.FileInfo
import studio.apps.chat.live.messageTime
import studio.engine.query.pictureFacts
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.OpContext
import studio.script.model.story.PictureFacts
import studio.ui.phone.media.mediaSender
import studio.ui.phone.media.pictureSheetState
import studio.ui.phone.media.readDetails
import studio.ui.phone.plugin.AppPluginHost

/** The message sheet has no selected page. Only an unambiguous single still can resolve there. */
internal fun AppPluginHost.readPicture(
    thread: ThreadId,
    item: Item.Bubble,
) = readPicture(thread, item, null)

/**
 * Resolve the visible picture again at the moment its details open, never from a retained row id. He stands in its
 * conversation or in the list, for the pictures of a conversation open over both. A page he has left is silent.
 */
internal fun AppPluginHost.readPicture(
    thread: ThreadId,
    item: Item.Bubble,
    selectedPage: Int?,
) {
    val session = chatPlayback()?.session ?: return
    val focus = session.state.value.director.focus
    val list = title.cast.threads.any { it.id == thread && OpContext.InApp(it.host) == focus }
    if (!list && focus != OpContext.InThread(thread)) return
    val photos = (services as? ChatServices)?.media(this)?.photos ?: return
    val pages = photos.pages(thread, item)
    val page = if (selectedPage == null) pages.singleOrNull() else pages.getOrNull(selectedPage)
    readDetails(session, AssetId(page?.id ?: return))
}

internal fun AppPluginHost.pictureDetails(
    page: OpenedPage,
    item: Item.Bubble,
    asset: AssetRef,
): ViewerDetails {
    val sender = title.cast.mediaSender(page.target.thread, item.from).orEmpty()
    val time =
        item.messageTime
            ?.clock
            ?.format()
            .orEmpty()
    val facts =
        (services as? ChatServices)
            ?.media(this)
            ?.photos
            ?.pack
            ?.pictureFacts(asset, item.messageTime)
    val sheet = pictureSheetState(facts ?: PictureFacts(sent = item.messageTime), lex)
    return ViewerDetails(sender, time, asset.aspect, page.origin, asset.picture, sheet)
}

internal fun AppPluginHost.pictureInfo(
    thread: ThreadId,
    item: Item.Bubble,
): FileInfo? {
    val photos = (services as? ChatServices)?.media(this)?.photos ?: return null
    val asset = photos.pages(thread, item).singleOrNull() ?: return null
    return photos.pack.pictureFacts(asset, item.messageTime).run { FileInfo(made, sent, device) }
}
