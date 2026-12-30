package studio.surfaces.timeline

import androidx.compose.runtime.Composable
import studio.engine.query.Timelines
import studio.engine.session.TitleSession
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfacePlugin

/** The night he lays himself. It is the same one with a question and without, as he left it. */
public interface TimelineSurface : SurfacePlugin {
    /** Without a question it can be looked at and answers nothing. [open] gets the source of a thing he wants to read. */
    @Composable
    public fun Night(open: (Target) -> Unit)
}

/** [coached] says whether the title shows a gesture once. Install one for each playback. */
public fun timelineSurface(
    session: TitleSession,
    pack: EpisodePack,
    coached: Boolean = true,
): TimelineSurface = TimelinePlugin(session, Timelines.of(pack), coached)
