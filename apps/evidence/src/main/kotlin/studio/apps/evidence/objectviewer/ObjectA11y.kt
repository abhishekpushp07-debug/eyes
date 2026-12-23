package studio.apps.evidence.objectviewer

private const val TURN = 15.0
private const val TILT = 10.0
private const val NO_ANGLE = 0.0
private const val NO_ZOOM = 1.0
private const val ZOOM_IN = 0.8
private const val ZOOM_OUT = NO_ZOOM / ZOOM_IN

internal enum class CameraStep(
    val yawDegrees: Double = NO_ANGLE,
    val pitchDegrees: Double = NO_ANGLE,
    val distanceFactor: Double = NO_ZOOM,
) {
    LEFT(yawDegrees = -TURN),
    RIGHT(yawDegrees = TURN),
    UP(pitchDegrees = TILT),
    DOWN(pitchDegrees = -TILT),
    CLOSER(distanceFactor = ZOOM_IN),
    FARTHER(distanceFactor = ZOOM_OUT),
    RESET,
}

internal data class PartChoice<R : Any>(
    val region: R?,
    val label: String,
)

internal data class ViewerLabels(
    val title: String,
    val description: String,
    val partsHeading: String,
    val actions: Map<CameraStep, String>,
    val elsewhere: String,
)

/** Presentation receives neutral labels and IDs only. The same options serve either viewer. */
internal class ObjectA11y<R : Any>(
    labels: ViewerLabels,
    parts: Map<R, String>,
    private val move: (CameraStep) -> Unit,
    private val select: (R) -> Unit,
    private val other: () -> Unit,
) {
    val labels: ViewerLabels = labels.copy(actions = buildMap { putAll(labels.actions) })
    val choices: List<PartChoice<R>> =
        buildList {
            parts.forEach { (region, label) -> add(PartChoice(region, label)) }
            add(PartChoice(null, labels.elsewhere))
        }

    fun idleTurn(
        requested: Boolean,
        screenReader: Boolean,
        reduceMotion: Boolean,
    ): Boolean = requested && !screenReader && !reduceMotion

    fun perform(step: CameraStep): Boolean {
        if (labels.actions[step].isNullOrBlank()) return false
        move(step)
        return true
    }

    fun choose(index: Int): Boolean {
        val item = choices.getOrNull(index) ?: return false
        if (item.region == null) other() else select(item.region)
        return true
    }
}
