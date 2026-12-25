package studio.apps.evidence.objectviewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton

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

internal fun defaultLabels(
    title: String,
    description: String,
): ViewerLabels =
    ViewerLabels(
        title,
        description,
        "Parts you can choose",
        mapOf(
            CameraStep.LEFT to "Turn left",
            CameraStep.RIGHT to "Turn right",
            CameraStep.UP to "Tilt up",
            CameraStep.DOWN to "Tilt down",
            CameraStep.CLOSER to "Closer",
            CameraStep.FARTHER to "Farther",
            CameraStep.RESET to "Reset",
        ),
        "Somewhere else",
    )

internal fun Modifier.cameraActions(options: ObjectA11y<String>): Modifier =
    semantics {
        contentDescription = listOf(options.labels.title, options.labels.description).joinToString(", ")
        customActions =
            options.labels.actions.map { (step, name) -> CustomAccessibilityAction(name) { options.perform(step) } }
    }

internal fun Modifier.partActions(
    options: ObjectA11y<String>,
    state: ObjectViewerState<*, *, *>,
): Modifier {
    val question = state.activeQuestion
    return semantics {
        contentDescription = options.labels.partsHeading
        customActions =
            options.choices.mapIndexed {
                index,
                item,
                ->
                CustomAccessibilityAction(item.label) {
                    question === state.activeQuestion && state.acceptsParts && options.choose(index)
                }
            }
    }
}

/** A previous pointer press or accessibility callback must keep its original selection. */
@Composable
internal fun AnswerControls(
    version: () -> Long,
    cancel: () -> Unit,
    confirm: () -> Unit,
) {
    val displayed = version()
    val haptic = LocalHapticPlayer.current
    val fallback = LocalHapticFeedback.current
    val tick = Studio.haptics.tick

    // Pressable supplies the physical tick. These retained semantic actions bypass its clickable node.
    fun answerClick(action: () -> Unit): Modifier =
        Modifier.semantics {
            onClick {
                if (displayed == version()) {
                    haptic?.invoke(tick) ?: fallback.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    action()
                }
                true
            }
        }
    key(displayed) {
        QuietButton("Cancel", cancel, answerClick(cancel))
        PrimaryButton("Confirm", confirm, answerClick(confirm))
    }
}
