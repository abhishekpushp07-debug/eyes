package studio.ui.phone.phone

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp

private const val WHOLE = 1f

/** What tells one phone from another before a word is read. */
@Immutable
internal data class PhoneLook(
    val case: Color,
)

internal fun GraphicsLayerScope.hold(away: Float) {
    scaleX = WHOLE - (WHOLE - HandOverTokens.AWAY_SCALE) * away
    scaleY = scaleX
}

internal fun GraphicsLayerScope.fall(
    part: Float,
    side: Float,
) {
    cameraDistance = HandOverTokens.CAMERA * density
    translationX = side * size.width * HandOverTokens.ASIDE * part
    translationY = size.height * HandOverTokens.DROP * part
    rotationX = HandOverTokens.PITCH * part
    rotationZ = side * HandOverTokens.ROLL * part
}

/** The case, lit from the upper left, one key at its side, and dark glass with the room in it. */
internal fun DrawScope.body(
    case: Color,
    corner: Dp,
    glass: Color,
) {
    val lit = lerp(case, Color.White, HandOverTokens.LIGHT)
    val shade = lerp(case, Color.Black, HandOverTokens.SHADE)
    val depth = HandOverTokens.keyDepth.toPx()
    drawRoundRect(
        shade,
        Offset(size.width + HandOverTokens.case.toPx() - depth, size.height * HandOverTokens.KEY_TOP),
        Size(depth + depth, HandOverTokens.keyHeight.toPx()),
        CornerRadius(depth),
    )
    val metal = Brush.linearGradient(listOf(lit, case, shade), Offset.Zero, Offset(size.width, size.height))
    slab(metal, HandOverTokens.case, corner)
    val edge = lerp(case, Color.White, HandOverTokens.EDGE_LIGHT)
    val line = Stroke(HandOverTokens.line.toPx())
    slab(Brush.linearGradient(listOf(edge, case, shade)), HandOverTokens.case, corner, line)
    slab(Brush.linearGradient(listOf(glass, glass)), HandOverTokens.bezel, corner)
    val sheen = listOf(Color.White.copy(alpha = HandOverTokens.SHEEN), Color.Transparent)
    val end = Offset(size.width * HandOverTokens.SHEEN_END, size.height * HandOverTokens.SHEEN_END)
    slab(Brush.linearGradient(sheen, Offset.Zero, end), HandOverTokens.bezel, corner)
}

private fun DrawScope.slab(
    brush: Brush,
    beyond: Dp,
    corner: Dp,
    style: DrawStyle = Fill,
) {
    val out = beyond.toPx()
    val box = Size(size.width + out + out, size.height + out + out)
    drawRoundRect(brush, Offset(-out, -out), box, CornerRadius(corner.toPx() + out), style = style)
}
