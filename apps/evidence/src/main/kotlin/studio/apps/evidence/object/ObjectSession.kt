package studio.apps.evidence.objectviewer

import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import studio.apps.evidence.board.BoardClue
import studio.apps.evidence.board.RestoredViewer
import studio.engine.session.SessionState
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
    internal val restoreKey get() = source.restoreKey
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
    val photos = StillPages(pin.stills, pin.parts.keys, state)

    // A tap waits for the double-tap timeout before the renderer can begin its own pick.
    val pickForQuestion: suspend (Float, Float) -> Unit by computedStateOf {
        val owner = if (state.phase == ViewerPhase.SHOWING) state.activeQuestion else null
        val handle: suspend (Float, Float) -> Unit = { x, y ->
            if (owner != null && state.activeQuestion === owner) pick(x, y)
        }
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
            is ViewerState.Failed -> fallback()
            is ViewerState.Loading -> Unit
        }
    }

    private fun fallback() {
        val question = state.activeQuestion
        val selected = state.answer?.takeIf { state.phase == ViewerPhase.SHOWING }
        state.showStills()
        if (selected != null && state.activeQuestion === question) restorePart(selected)
    }

    suspend fun pick(
        x: Float,
        y: Float,
    ) {
        val token = state.beginPick() ?: return
        val selected = viewer?.pick(x, y)?.value?.takeIf { it in pin.parts }
        state.picked(token, selected)
    }

    // Changing photos clears the selection. Restore the matching side first, then the selection.
    fun restorePart(part: String) {
        if (state.phase == ViewerPhase.STILLS && part != pin.miss) photos.reveal(part)
        state.select(part)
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

/** The board saves identifiers only. A recreated detail owns a new renderer and a fresh question bridge. */
internal class ObjectEntry(
    private val pin: ObjectPin,
    private val clue: BoardClue?,
) {
    private val questions = pin.questions()
    private var pending: RestoredViewer? = null
    var opening by mutableStateOf<ObjectSession?>(null)
        private set

    fun restore(
        allow3d: Boolean,
        allowance: Int,
    ) {
        val saved = clue?.takeViewer(pin.restoreKey, allow3d, pin.stills.size) ?: return
        pending = saved
        open(!saved.stills, allowance)
        opening?.photos?.page(saved.page)
    }

    fun open(
        use3d: Boolean,
        allowance: Int,
    ) {
        opening =
            ObjectSession(pin, use3d, true, allowance) { q, asset, region ->
                questions?.confirm(q, asset, region)
            }
    }

    fun bind(
        session: ObjectSession,
        publication: SessionState?,
    ) {
        if (session !== opening) return
        val state = session.state
        state.question(publication?.let { questions?.bind(it) })
        val board = clue ?: return
        when (state.phase) {
            ViewerPhase.CLOSED, ViewerPhase.CLOSING -> {
                return board.closeViewer()
            }

            ViewerPhase.LOADING -> {
                if (pending != null) return
            }

            ViewerPhase.STILLS, ViewerPhase.SHOWING -> {
                val region = pending?.takeRegion { state.hasQuestion && (it in pin.parts || it == pin.miss) }
                region?.let(session::restorePart)
                pending = null
            }
        }
        board.preview(pin.restoreKey, state.answer, state.phase == ViewerPhase.STILLS, session.photos.index)
    }

    /** Save can run before the closing frame. Destruction alone must preserve the board selection. */
    fun dismiss(
        session: ObjectSession,
        timeMs: Long,
    ) {
        if (session !== opening) return
        pending = null
        clue?.closeViewer()
        session.state.close(timeMs)
    }

    fun closed() {
        opening = null
    }

    fun dispose() {
        opening?.state?.dispose()
        questions?.close()
    }
}
