package studio.apps.photos.view

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.engine.query.GalleryView
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.ir.Details
import studio.script.model.ir.Target
import studio.script.model.words.P58Words
import studio.ui.phone.media.SheetAnswers
import studio.ui.phone.media.SheetOrigin
import studio.ui.phone.media.mediaSender
import studio.ui.phone.media.rememberPictureAnswers
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute

/** What the story takes from a picture right now. Without a question nothing in a picture answers. */
internal class StoryLinks(
    /** The place a finger showed, and the marked thing that lies there. Null: nothing the writer marked. */
    val spot: ((AssetId, String?) -> Unit)? = null,
    val sheet: (AssetId) -> SheetAnswers = { SheetAnswers() },
    val read: (AssetId) -> Unit = {},
    val origins: (GalleryView.Picture) -> List<SheetOrigin> = { emptyList() },
)

@Composable
internal fun rememberStoryLinks(
    session: TitleSession,
    host: AppPluginHost,
): StoryLinks {
    val answers = rememberPictureAnswers(session)
    return remember(session, host, answers) {
        StoryLinks(answers.spot, answers.sheet, { asset -> host.read(session, asset) }, host::origins)
    }
}

/** Some stories go on as soon as the player has read what a picture says about itself. */
private fun AppPluginHost.read(
    session: TitleSession,
    asset: AssetId,
) {
    val offered =
        session.state.value.interaction
            ?.actTargets ?: return
    val file = Target.File(asset)
    listOf(Details(file), file).firstOrNull { it in offered }?.let { intent(Intent.Play(Input.Act(it))) }
}

/** The messages that brought it, by the name their conversation shows. */
private fun AppPluginHost.origins(picture: GalleryView.Picture): List<SheetOrigin> =
    picture.senders.mapNotNull { sender ->
        val name = title.cast.mediaSender(sender.thread, sender.from) ?: return@mapNotNull null
        val app =
            title.cast.threads
                .singleOrNull { it.id == sender.thread }
                ?.host ?: return@mapNotNull null
        SheetOrigin(lex.text(P58Words.MESSAGE, "sender" to name)) {
            nav.open(app, AppRoute(app, sender.thread, sender.seq.toLong()))
        }
    }
