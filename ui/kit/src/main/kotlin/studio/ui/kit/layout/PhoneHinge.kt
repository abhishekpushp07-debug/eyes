package studio.ui.kit.layout

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntRect

/** An occluding hinge in local window pixels. A flat open display remains one pane. */
@Immutable
public sealed interface PhonePosture {
    public data object Flat : PhonePosture

    public data class Vertical(
        val left: Int,
        val right: Int,
    ) : PhonePosture

    public data class Horizontal(
        val top: Int,
        val bottom: Int,
    ) : PhonePosture
}

internal fun hingePhoneBounds(
    window: IntRect,
    widthLimit: Int,
    posture: PhonePosture,
): IntRect = phoneBounds(window, widthLimit, window.largestPane(posture))

private fun fits(
    bounds: IntRange,
    start: Int,
    end: Int,
): Boolean = start in bounds && end in start..bounds.last

private fun IntRect.largestPane(posture: PhonePosture): IntRect =
    when (posture) {
        PhonePosture.Flat -> {
            this
        }

        is PhonePosture.Vertical -> {
            when {
                !fits(left..right, posture.left, posture.right) -> this
                posture.left - left >= right - posture.right -> copy(right = posture.left)
                else -> copy(left = posture.right)
            }
        }

        is PhonePosture.Horizontal -> {
            when {
                !fits(top..bottom, posture.top, posture.bottom) -> this
                posture.top - top >= bottom - posture.bottom -> copy(bottom = posture.top)
                else -> copy(top = posture.bottom)
            }
        }
    }
