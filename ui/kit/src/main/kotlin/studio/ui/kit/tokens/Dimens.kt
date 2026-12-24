package studio.ui.kit.tokens

import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Elevation uses a surface tier and an optional outline. */
@Immutable
public object Dimens {
    public val space2: Dp = HAIR.dp
    public val space4: Dp = TIGHT.dp
    public val space8: Dp = COMPACT.dp
    public val space12: Dp = CLOSE.dp
    public val space16: Dp = NORMAL.dp
    public val space24: Dp = ROOMY.dp
    public val space32: Dp = WIDE.dp
    public val minTouchTarget: Dp = TARGET.dp
    public val maxContentWidth: Dp = READABLE.dp
    public val outline: Dp = EDGE.dp
}

public fun Modifier.minimumTouchTarget(): Modifier =
    sizeIn(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)

private const val HAIR = 2
private const val TIGHT = 4
private const val COMPACT = 8
private const val CLOSE = 12
private const val NORMAL = 16
private const val ROOMY = 24
private const val WIDE = 32
private const val TARGET = 48
private const val READABLE = 560
private const val EDGE = 1
