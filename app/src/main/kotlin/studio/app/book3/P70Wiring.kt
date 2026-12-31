package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import studio.app.LocalTitleFeedback
import studio.apps.files.play.LocalPlayPapers
import studio.media.audio.TitleSound
import studio.surfaces.hearing.HearingPlugin
import studio.surfaces.hearing.RoomSound
import studio.ui.kit.tokens.Sounds
import studio.ui.phone.plugin.SurfacePlugin

/** Phase 70: hearing and questioning. One room asks all four kinds of question, so his table is the same in all of them. */
internal object P70Wiring : PhaseWiring {
    override fun tools(at: PlayingTitle): List<SurfacePlugin> {
        val room =
            HearingPlugin(
                at.owner,
                at.title.cast,
                at.pack.pins,
                at.card,
                ::roomSound,
                at.tools.feedback.choices,
                at.title.manifest.phone.gestureCoach,
            )
        return listOf(room) + ALIKE.map(room::asked)
    }

    /** What the clerk has written lies in his files, while the hearing goes on and evenings later. */
    @Composable
    override fun Around(
        at: PlayingTitle,
        content: @Composable () -> Unit,
    ) = CompositionLocalProvider(LocalPlayPapers provides remember(at) { HisRecords(at) }, content)

    private val ALIKE = listOf("chain", "objection", "plea")
}

/** What the title plays in the room, and nothing without it. His own settings hold for every sound. */
@Composable
private fun roomSound(): RoomSound {
    val audio = LocalTitleFeedback.current?.audio
    return remember(audio) { audio?.let(::RoomOnThePhone) ?: RoomSound }
}

internal class RoomOnThePhone(
    private val audio: TitleSound,
) : RoomSound {
    override fun knock() = audio.cue(Sounds.paper)

    override fun sink(ms: Int) = audio.hush(quiet = true, ms)

    override fun rise() = audio.hush(quiet = false, RISE_MS)
}

private const val RISE_MS = 300
