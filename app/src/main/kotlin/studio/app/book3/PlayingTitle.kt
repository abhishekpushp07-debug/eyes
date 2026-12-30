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
import studio.ui.phone.plugin.SurfacePlugin

/**
 * What the phone has at hand when it installs one episode. A new playback gets a new one, and so does the phone when it
 * comes back from the settings.
 */
@Stable
@Suppress("LongParameterList") // All that a phase may need to know of the phone, in one place.
internal class PlayingTitle(
    val title: TitlePack,
    val pack: EpisodePack,
    val owner: TitleSession,
    val tools: PlaybackTools,
    val details: ProofLinks,
    private val first: PlayingTitle? = null,
) {
    init {
        require(pack.header.title == title.manifest.id)
    }

    /** The same evening with other names for the people in it. */
    fun named(title: TitlePack) = PlayingTitle(title, pack, owner, tools, details, first ?: this)

    /** As the writer calls everybody, whatever the phone in hand has saved. */
    val cast: Cast get() = (first ?: this).title.cast

    /** The registered card. A tool that cannot be drawn hands its question to it. */
    val card: SurfacePlugin = sessionCard(owner, title.manifest.vocab.tools.keys, tools.feedback.choices)

    /** One for the tool and the conversation, under all names, so that both know where he left it. Null without a player. */
    val films: FilmPages? by lazy(LazyThreadSafetyMode.NONE) {
        if (first ==
            null
        ) {
            P54Wiring.films(this)
        } else {
            first.films
        }
    }
}
