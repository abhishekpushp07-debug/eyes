package studio.apps.evidence.objectviewer

import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.ImageBitmap
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.render.scene3d.api.Availability
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.Scene3d
import studio.render.scene3d.api.Viewer3d
import studio.render.scene3d.api.ViewerState
import studio.script.model.ir.PictureMetadata

public data class ObjectStill(
    val asset: AssetId,
    val image: ImageBitmap,
    val metadata: PictureMetadata,
)

public data class ObjectDescription(
    val title: String,
    val alt: String,
)

/** The host owns the decoded stills and the title-scoped renderer. Reuse one binding per pin. */
public class ObjectPin internal constructor(
    description: ObjectDescription,
    model: ModelRef,
    stills: List<ObjectStill>,
    internal val scene: Scene3d,
    private val source: ObjectQuestions,
) {
    public constructor(
        description: ObjectDescription,
        model: ModelRef,
        stills: List<ObjectStill>,
        scene: Scene3d,
        session: TitleSession? = null,
    ) : this(description, model, stills, scene, ObjectQuestions(session, model.asset))

    internal val session: TitleSession? get() = source.session
    public val title: String = description.title
    public val alt: String = description.alt
    internal val model = model.copy(hotspots = model.hotspots.toList())
    internal val stills = stills.toList()
    internal val parts = model.hotspots.associate { it.region.value to it.altLabel }
    internal val labels = defaultLabels(title, alt)
    internal val miss = generateSequence("__elsewhere__") { "${it}_" }.first { it !in parts }

    internal fun questions(): SessionHotspots? =
        session?.let { SessionHotspots(it, source::accepts, model.asset, parts.keys + miss) }
}

private const val HALF_TURN = 180.0
private const val DISABLED = 0

/** One opening owns exactly one renderer, even when availability or preference changes mid-view. */
internal class ObjectSession(
    val pin: ObjectPin,
    enabled: Boolean,
    eligibleTier: Boolean,
    allowance: Int,
    submit: (HotspotQuestion, AssetId, String) -> Unit,
) {
    private val available = pin.scene.availability.value !is Availability.Unavailable
    private val policy = ObjectPolicy(enabled, eligibleTier, allowance > DISABLED, available)
    val viewer = if (policy.use3d) pin.scene.open(pin.model) else null
    val state = ObjectViewerState(pin.model.asset, viewer != null, { viewer?.close() }, submit)
    val visibleViewer: Viewer3d?
        get() = if (state.phase == ViewerPhase.STILLS || state.phase == ViewerPhase.CLOSED) null else viewer
    val photos = StillPages(pin.stills, state)

    // A tap waits for the double-tap timeout before the renderer can begin its own pick.
    val pickForQuestion: suspend (Float, Float) -> Unit by computedStateOf {
        val owner = state.activeQuestion
        val handle: suspend (Float, Float) -> Unit = { x, y -> if (state.activeQuestion === owner) pick(x, y) }
        handle
    }
    val options =
        ObjectA11y(
            pin.labels,
            pin.parts,
            ::move,
            state::select,
            { state.select(pin.miss) },
        )

    init {
        viewer?.allowance(allowance)
    }

    fun update(
        status: ViewerState,
        timeMs: Long,
    ) {
        when (status) {
            ViewerState.Showing -> state.firstFrame(timeMs)
            is ViewerState.Failed -> state.showStills()
            is ViewerState.Loading -> Unit
        }
    }

    suspend fun pick(
        x: Float,
        y: Float,
    ) {
        val token = state.beginPick() ?: return
        val selected = viewer?.pick(x, y)?.value?.takeIf { it in pin.parts }
        state.picked(token, selected)
    }

    fun move(step: CameraStep) {
        if (state.phase == ViewerPhase.STILLS) return photos.move(step)
        val camera = viewer ?: return
        val unit = camera.width / HALF_TURN
        when (step) {
            CameraStep.RESET -> camera.reset()
            CameraStep.CLOSER, CameraStep.FARTHER -> camera.zoom(step.distanceFactor.toFloat())
            else -> camera.orbit((step.yawDegrees * unit).toFloat(), (step.pitchDegrees * unit).toFloat())
        }
    }
}
