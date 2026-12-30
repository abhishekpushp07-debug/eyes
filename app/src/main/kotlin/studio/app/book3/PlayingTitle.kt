package studio.app.book3

import androidx.compose.runtime.Stable
import studio.app.PlaybackTools
import studio.app.ProofLinks
import studio.engine.session.TitleSession
import studio.script.model.Cast
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.surfaces.film.FilmPages
import studio.surfaces.sessionCard
import studio.surfaces.timeline.TimelineSurface
import studio.ui.phone.plugin.SurfacePlugin

/**
 * What the phone has at hand when it installs one episode. A new playback gets a new one, and so does the phone when it
 * comes back from the settings.
 */
@Stable
internal class PlayingTitle(
    val title: TitlePack,
    val pack: EpisodePack,
    val owner: TitleSession,
    val tools: PlaybackTools,
    val details: ProofLinks,
) {
    init {
        require(pack.header.title == title.manifest.id)
    }

    /** The same evening with other names for the people in it. */
    fun named(title: TitlePack): PlayingTitle =
        PlayingTitle(title, pack, owner, tools, details).also { it.first = first ?: this }

    /** The one that was made for this playback. Null in it itself. */
    private var first: PlayingTitle? = null

    /** As the writer calls everybody, whatever the phone in hand has saved. */
    val cast: Cast get() = (first ?: this).title.cast

    /** The registered card. A tool that cannot be drawn hands its question to it. */
    val card: SurfacePlugin = sessionCard(owner, title.manifest.vocab.tools.keys, tools.feedback.choices)

    /** One for the tool and the conversation, under every name, so both know where he left it. Null without a player. */
    val films: FilmPages? by lazy(LazyThreadSafetyMode.NONE) {
        first.let { if (it == null) P54Wiring.films(this) else it.films }
    }

    /** The night he lays out, one under every name. A question and the board of his evidence open the same one. */
    val night: TimelineSurface by lazy(LazyThreadSafetyMode.NONE) {
        first.let { if (it == null) P67Wiring.night(this) else it.night }
    }
}
