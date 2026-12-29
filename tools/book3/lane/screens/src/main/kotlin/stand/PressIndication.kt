package studio.ui.kit.components

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.DelegatableNode
import studio.ui.kit.tokens.MotionSpec

/** The real one follows a finger through Android's layout rectangles. A still picture needs none of it. */
internal class PressIndication(
    @Suppress("unused") private val motion: MotionSpec,
) : IndicationNodeFactory {
    val observer: Modifier = Modifier

    override fun create(interactionSource: InteractionSource): DelegatableNode = object : Modifier.Node() {}

    override fun equals(other: Any?): Boolean = this === other

    override fun hashCode(): Int = System.identityHashCode(this)
}
