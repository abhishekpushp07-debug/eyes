package studio.apps.chat.media

import studio.apps.chat.ChatServices
import studio.apps.chat.chatPlayback
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.ui.phone.plugin.AppPluginHost

/** Resolve the visible picture again at the moment its details open, never from a retained row id. */
internal fun AppPluginHost.readPicture(
    thread: ThreadId,
    item: Item.Bubble,
) {
    val state = chatPlayback()?.session?.state?.value ?: return
    if (!state.allowsMedia() || state.director.mode != DirectorMode.IDLE) return
    if (state.director.focus != OpContext.InThread(thread)) return
    val offered = state.interaction?.actTargets ?: return
    if (offered.none { it is Target.File }) return
    val photos = (services as? ChatServices)?.media(this)?.photos ?: return
    val page = photos.pages(thread, item).singleOrNull() ?: return
    val target = Target.File(AssetId(page.id))
    if (target in offered) intent(Intent.Play(Input.Act(target)))
}

internal fun AppPluginHost.pictureDetails(
    page: OpenedPage,
    item: Item.Bubble,
    asset: AssetRef,
): ViewerDetails {
    val sender = title.cast.mediaSender(page.target.thread, item.from).orEmpty()
    val time =
        item.at
            ?.clock
            ?.format()
            .orEmpty()
    return ViewerDetails(sender, time, asset.aspect, page.origin, asset.picture)
}
