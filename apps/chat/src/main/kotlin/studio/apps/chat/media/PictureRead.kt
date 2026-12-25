package studio.apps.chat.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import studio.apps.chat.ChatServices
import studio.apps.chat.chatPlayback
import studio.apps.chat.live.FileInfo
import studio.apps.chat.live.lines
import studio.apps.chat.live.messageTime
import studio.apps.chat.live.time
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.AssetRef
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.ui.phone.plugin.AppPluginHost

/** The message sheet has no selected page. Only an unambiguous single still can resolve there. */
internal fun AppPluginHost.readPicture(
    thread: ThreadId,
    item: Item.Bubble,
) = readPicture(thread, item, null)

/** Resolve the visible picture again at the moment its details open, never from a retained row id. */
internal fun AppPluginHost.readPicture(
    thread: ThreadId,
    item: Item.Bubble,
    selectedPage: Int?,
) {
    val state = chatPlayback()?.session?.state?.value ?: return
    if (!state.allowsMedia() || state.director.mode == DirectorMode.ENDED) return
    if (state.director.focus != OpContext.InThread(thread)) return
    val offered = state.interaction?.actTargets ?: return
    val photos = (services as? ChatServices)?.media(this)?.photos ?: return
    val pages = photos.pages(thread, item)
    val page = if (selectedPage == null) pages.singleOrNull() else pages.getOrNull(selectedPage)
    val target = Target.File(AssetId(page?.id ?: return))
    if (target in offered) intent(Intent.Play(Input.Act(target)))
}

/** A picture is saved with its message, by hand or as the card that the story offers for it. */
@Composable
internal fun AppPluginHost.saving(page: PhotoPage): Saving {
    val offer = remember(page) { session.matchingOffer(page.thread, page.item.seq) }
    val pins = session.pins.collectAsState(initial = null).value ?: return Saving.OPEN
    val saved = pins.saved.any { it.thread == page.thread && it.seq == page.item.seq }
    return when {
        saved || (offer != null && offer in pins.held) -> Saving.SAVED
        offer != null || session.canSavePin() -> Saving.OPEN
        else -> Saving.FULL
    }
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
    val sent = item.messageTime?.let { lex.time(LexKeys.LIVE_INFO_SENT, it) } ?: item.at?.date?.format()
    val fields = asset.fileInfo(item.messageTime).lines(lex, item.messageTime)
    val panel = (listOfNotNull(sent) + fields).joinToString("\n")
    return ViewerDetails(sender, time, panel, page.origin, asset.picture)
}

internal fun AppPluginHost.pictureInfo(
    thread: ThreadId,
    item: Item.Bubble,
): FileInfo? {
    val photos = (services as? ChatServices)?.media(this)?.photos ?: return null
    return photos.pages(thread, item).singleOrNull()?.fileInfo(item.messageTime)
}

private fun AssetRef.fileInfo(at: StoryInstant?): FileInfo {
    val sent = details?.sent?.onOrBefore(at)
    val taken = details?.taken?.onOrBefore(sent ?: at)
    return FileInfo(taken, sent, details?.device)
}

private const val PREVIOUS_DAY_MINUTES = -1440L

/** The file precedes the message and capture precedes dispatch, including across midnight. */
private fun StoryClock.onOrBefore(limit: StoryInstant?): StoryInstant? {
    if (limit == null) return null
    val sameDay = StoryInstant(limit.date, this)
    return if (sameDay > limit) sameDay + PREVIOUS_DAY_MINUTES else sameDay
}
