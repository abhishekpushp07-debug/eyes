package studio.apps.files.doc

import java.util.Random
import studio.script.model.ir.Hand

public data class HandStyle(
    val family: String,
    val italic: Boolean = false,
    val skewX: Float = 0f,
    val spacingEm: Float = 0f,
)

public data class InkPlacement(
    val style: HandStyle,
    val ink: String?,
    val rotationDegrees: Float = 0f,
    val dxDp: Float = 0f,
    val dyDp: Float = 0f,
)

/** One startup snapshot. Probe for actual family availability, excluding platform substitutions. */
public class Hands(hasFamily: (String) -> Boolean) {
    private val a = if (hasFamily("cursive")) HandStyle("cursive") else HandStyle("serif", true, -.12f, .02f)
    private val b = if (hasFamily("casual")) HandStyle("casual") else HandStyle("serif", true, .08f, .06f)

    public fun style(slot: Slot): HandStyle = when (slot.hand) {
        Hand.HAND_A -> a
        Hand.HAND_B -> b
        Hand.TYPED -> when (slot.face) {
            FontRole.MONOSPACE -> HandStyle("monospace")
            FontRole.SERIF -> HandStyle("serif")
            FontRole.SANS_SERIF -> HandStyle("sans-serif")
        }
    }

    /** Record once per slot. Reuse the same block seed for every line of one annotation. */
    public fun place(slot: Slot, blockSeed: Long): InkPlacement {
        val style = style(slot)
        if (slot.part != Part.ANNOTATION) return InkPlacement(style, slot.ink)
        val random = Random(blockSeed)
        val tilt = (if (random.nextBoolean()) 1f else -1f) * (.5f + random.nextFloat())
        return InkPlacement(style, slot.ink, tilt, 1f + random.nextFloat() * 2f, random.nextFloat() - .5f)
    }
}
