package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import studio.app.LocalTitleFeedback
import studio.app.RootHost
import studio.app.RootState
import studio.engine.query.Field
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.ir.Target
import studio.script.model.story.FieldBrief
import studio.script.model.story.plans
import studio.script.model.words.P65Words
import studio.surfaces.coach.Finger
import studio.surfaces.coach.Gesture
import studio.surfaces.coach.coached
import studio.surfaces.field.FieldMedia
import studio.surfaces.field.FieldMemory
import studio.surfaces.field.fieldSurface
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/** Units stand at the lower edge of a raid, doors on the plan above them. */
private val UNIT = Finger(0.25f, 0.8f)
private val DOOR = Finger(0.6f, 0.35f)

/** Phase 65: the field kit. A watch, a walk and a raid are one tool. */
internal object P65Wiring : PhaseWiring {
    private var kept: Pair<TitleSession, FieldMemory>? = null

    override fun tools(at: PlayingTitle): List<SurfacePlugin> {
        val plans by lazy { at.pack.plans() }
        val pictures =
            at.tools.media
                ?.images
                ?.forComparison(at.title, at.pack)
        val media = FieldMedia({ plans[it] }, { still -> pictures?.invoke(still.value) }) { at.rememberVoice() }
        val field = fieldSurface(at.owner, memory(at.owner), at.card, media) { LocalPlayerClock.current.wish() }
        return listOf(RaidCoached(field, at))
    }

    /** The settings take the page away and bring it back with a new title at hand. The scene goes on where it stood. */
    private fun memory(owner: TitleSession): FieldMemory =
        kept?.takeIf { it.first === owner }?.second ?: FieldMemory().also { kept = owner to it }

    /** With the title its scene goes too. */
    @Composable
    override fun Outside(
        host: RootHost,
        content: @Composable () -> Unit,
    ) {
        val state by host.state.collectAsState()
        LaunchedEffect(state) { if (state !is RootState.InTitle) kept = null }
        content()
    }
}

/** Only the raid asks for two touches that belong together. The other scenes have one plain button for each thing. */
private class RaidCoached(
    private val field: SurfacePlugin,
    private val at: PlayingTitle,
) : SurfacePlugin by field {
    private val raid =
        field.coached(at.owner, at.title.manifest.phone.gestureCoach, Gesture(UNIT, DOOR, P65Words.HINT))

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame by at.owner.state.collectAsState()
        val isRaid = remember(request.interaction.index) { Field.view(frame)?.brief is FieldBrief.Raid }
        (if (isRaid) raid else field).Surface(request, host)
    }
}

/** The voices of the calls speak through the one voice of the title: a note falls silent, music goes low. */
@Composable
private fun PlayingTitle.rememberVoice(): suspend (AssetId) -> Unit {
    val sound = LocalTitleFeedback.current?.audio
    return remember(this, sound) {
        { call -> if (sound != null) voice(call)?.let { speak(it) { silence, volume -> sound.lease(silence, volume) } } }
    }
}
