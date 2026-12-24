package studio.ui.kit.tokens

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

@Immutable
public object Shapes {
    public val bubble: Shape = RoundedCornerShape(BUBBLE.dp)
    public val card: Shape = RoundedCornerShape(CARD.dp)
    public val sheet: Shape = RoundedCornerShape(topStart = SHEET.dp, topEnd = SHEET.dp)
    public val pill: Shape = CircleShape
}

private const val BUBBLE = 18
private const val CARD = 16
private const val SHEET = 28
