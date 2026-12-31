package studio.app.book3

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import studio.apps.files.documentSource
import studio.apps.files.log.rowSource
import studio.engine.query.Timelines
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.surfaces.timeline.TimelineSurface
import studio.surfaces.timeline.timelineSurface
import studio.ui.phone.plugin.NightBoard
import studio.ui.phone.plugin.SurfacePlugin

/** Phase 67: the time line. */
internal object P67Wiring : PhaseWiring {
    override fun tools(at: PlayingTitle): List<SurfacePlugin> = listOf(at.night)

    fun night(at: PlayingTitle): TimelineSurface =
        timelineSurface(at.owner, at.pack, at.title.manifest.phone.gestureCoach)

    /** The same line behind the board of his evidence. Null where the title says nothing about its times. */
    fun board(at: PlayingTitle): NightBoard? {
        val timelines = Timelines.of(at.pack) ?: return null
        val owner = at.owner
        val row = rowSource(owner, at.title.cast, at.pack)
        val document = documentSource(owner, at.pack)
        return NightBoard(
            lies = {
                val frame = owner.state.collectAsState().value
                // The newest frame, not the one that was drawn: a board of a frame that has passed is empty.
                remember(frame) { timelines.board(owner, owner.state.value).entries.isNotEmpty() }
            },
            paper = { source ->
                when (source) {
                    is LogRowTarget -> {
                        ({ row(source) })
                    }

                    is Target.Line -> {
                        owner
                            .savedLines(
                                owner.state.value,
                            ).find { it.line == source }
                            ?.let { { document(it) } }
                    }

                    else -> {
                        null
                    }
                }
            },
            frame = { owner.state.value },
            draw = { open ->
                at.night.Night { source, line ->
                    if (source is Target.Message) {
                        line?.let { at.tools.links.openOver(source.thread, it) }
                    } else {
                        open(source)
                    }
                }
            },
        )
    }
}
