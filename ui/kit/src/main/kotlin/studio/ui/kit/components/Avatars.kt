package studio.ui.kit.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import studio.kernel.AssetId
import studio.kernel.Graphemes
import studio.kernel.Hash
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.ui.kit.Studio

private const val JADE = 0xFF24665A
private const val INDIGO = 0xFF465493
private const val RUST = 0xFF904827
private const val PLUM = 0xFF763E79
private const val BLUE = 0xFF255C83
private const val ROSE = 0xFF91425D
private const val MOSS = 0xFF4E652F
private const val TEAL = 0xFF1E6574
private const val MASK = 7L
private const val FIRST = 0
private const val SINGLE = 1
private const val LETTER_RATIO = 0.42f
private const val HEIGHT_RATIO = 0.56f
private val palette =
    listOf(Color(JADE), Color(INDIGO), Color(RUST), Color(PLUM), Color(BLUE), Color(ROSE), Color(MOSS), Color(TEAL))

internal fun avatarColor(id: String): Color = palette[(Hash.fnv1a64(id) and MASK).toInt()]

/** Uppercase one grapheme, optionally starting at the first letter or digit. */
public fun nameInitial(
    name: String,
    skipNonAlphanumeric: Boolean,
): String {
    var index = FIRST
    while (skipNonAlphanumeric && index < name.length) {
        val point = name.codePointAt(index)
        if (Character.isLetterOrDigit(point)) break
        index += Character.charCount(point)
    }
    val initial = Graphemes.take(name.substring(index), SINGLE)
    return Graphemes.take(initial.uppercase(), SINGLE)
}

/** Place the loaded image above the placeholder. The circle clips the image and owns its accessible name. */
@Composable
public fun Avatar(
    contact: Contact,
    size: Dp,
    modifier: Modifier = Modifier,
    image: (@Composable BoxScope.(AssetId) -> Unit)? = null,
) {
    val initial = remember(contact.name) { nameInitial(contact.name, skipNonAlphanumeric = true) }
    val unknown = contact.kind == ContactKind.UNKNOWN_NUMBER || initial.isBlank()
    val background = if (unknown) Studio.colors.surface3 else remember(contact.id) { avatarColor(contact.id.value) }
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .clearAndSetSemantics { contentDescription = contact.name },
        contentAlignment = Alignment.Center,
    ) {
        if (unknown) {
            Silhouette(group = false)
        } else {
            val style = Studio.type.label
            val letter =
                remember(style, size) {
                    style.copy(
                        fontSize = (size.value * LETTER_RATIO).sp,
                        lineHeight = (size.value * HEIGHT_RATIO).sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            Text(initial, style = letter, color = Color.White, maxLines = SINGLE)
        }
        contact.avatar?.let { id -> image?.invoke(this, id) }
    }
}

@Composable
public fun GroupAvatar(
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Box(modifier.size(size).clip(CircleShape).background(Studio.colors.surface3)) {
        Silhouette(group = true)
    }
}

private const val HEAD = 0.13f
private const val FACE = 0.37f
private const val BODY = 0.25f
private const val BASE = 0.73f
private const val HALF = 0.5f
private const val GROUP_LEFT = 0.36f
private const val GROUP_RIGHT = 0.64f
private const val GROUP_SCALE = 0.78f
private const val FULL_SIZE = 1f
private const val TOP_ARC = 180f

@Composable
private fun BoxScope.Silhouette(group: Boolean) {
    val ink = Studio.colors.onSurfaceMedium
    Canvas(Modifier.matchParentSize()) {
        if (group) {
            person(GROUP_LEFT, GROUP_SCALE, ink)
            person(GROUP_RIGHT, GROUP_SCALE, ink)
        } else {
            person(HALF, FULL_SIZE, ink)
        }
    }
}

private fun DrawScope.person(
    center: Float,
    scale: Float,
    ink: Color,
) {
    val side = size.minDimension
    val radius = side * scale * BODY
    drawCircle(ink, side * scale * HEAD, Offset(side * center, side * FACE))
    drawArc(
        ink,
        TOP_ARC,
        TOP_ARC,
        useCenter = true,
        topLeft = Offset(side * center - radius, side * BASE - radius),
        size =
            androidx.compose.ui.geometry
                .Size(radius + radius, radius + radius),
    )
}
