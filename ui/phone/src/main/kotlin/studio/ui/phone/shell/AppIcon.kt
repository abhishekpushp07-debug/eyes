package studio.ui.phone.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Badge
import studio.ui.kit.components.Pressable
import studio.ui.kit.tokens.ColorTokens

internal data class HomeApp(
    val id: AppId,
    val label: String,
    val asset: AssetId?,
    val dock: Boolean,
)

@Stable
internal class IconContent(
    val badge: @Composable () -> Int,
    val background: Color,
    val draw: @Composable (AssetId?) -> Unit,
) {
    constructor(
        badge: State<Int>,
        background: Color,
        draw: @Composable (AssetId?) -> Unit,
    ) : this({ badge.value }, background, draw)

    var bounds: Rect = Rect.Zero
        private set

    fun place(coordinates: LayoutCoordinates) {
        bounds = coordinates.boundsInRoot()
    }
}

private const val ICON_DP = 56
private const val ROUNDING_PERCENT = 25
private val iconSize = ICON_DP.dp
private val iconShape = RoundedCornerShape(ROUNDING_PERCENT)
private const val LABEL_LINES = 2
private const val LABEL_GAP = 4
private const val EMPTY_BADGE = 0

@Composable
internal fun appIcon(
    app: HomeApp,
    content: IconContent,
    style: TextStyle,
    open: (AppId) -> Unit,
    badge: @Composable (Int) -> Unit,
) {
    val answer = LocalHomeAnswer.current
    val tile: @Composable () -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.TopEnd) {
                Box(
                    Modifier
                        .size(iconSize)
                        .onPlaced {
                            content.place(it)
                        }.background(content.background, iconShape),
                    contentAlignment = Alignment.Center,
                ) {
                    content.draw(app.asset)
                }
                iconBadge(content.badge, badge)
            }
            BasicText(
                app.label,
                modifier = Modifier.padding(top = LABEL_GAP.dp),
                maxLines = LABEL_LINES,
                style = style.copy(textAlign = TextAlign.Center),
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (answer == null) {
        Pressable(onClick = { open(app.id) }, content = tile)
    } else {
        Box(
            Modifier.combinedClickable(
                role = Role.Button,
                onLongClickLabel = Studio.lexicon.text(LexKeys.LIVE_MENU_USE),
                onLongClick = { answer.select(app) },
                onClick = { open(app.id) },
            ),
        ) { tile() }
    }
}

@Composable
private fun iconBadge(
    count: @Composable () -> Int,
    draw: @Composable (Int) -> Unit,
) {
    val value = count()
    if (value > EMPTY_BADGE) draw(value)
}

/** Derive the tile from the manifest position so dock moves and badge updates keep its identity. */
internal fun ColorTokens.tileTints(): List<Color> = listOf(accent, link, pin, danger, proofRight)

@Composable
internal fun homeBadge(count: Int) {
    val gap = Studio.dimens.space8
    Badge(
        count,
        Modifier
            .offset(x = gap, y = -gap)
            .background(Studio.colors.surface0, Studio.shapes.pill)
            .padding(Studio.dimens.space2),
    )
}
