package studio.surfaces.film

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.script.model.words.P54Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable

/** Whether films and walls are read as lists. One for the whole phone: who needs it needs it at the next question too. */
@Stable
internal class AsList {
    private var chosen by mutableStateOf<Boolean?>(null)

    /** Without a choice a page opens with it for whoever has the screen read to them. */
    @Composable
    fun open(): Boolean {
        val reader = LocalContext.current.getSystemService(AccessibilityManager::class.java)
        val listens = remember(reader) { reader?.isTouchExplorationEnabled == true }
        return chosen ?: listens
    }

    fun show(open: Boolean) {
        chosen = open
    }
}

internal val LocalAsList = staticCompositionLocalOf<AsList?> { null }

@Composable
internal fun rememberAsList(): AsList = LocalAsList.current ?: remember { AsList() }

/** Among the controls, for everybody. */
@Composable
internal fun ListButton(list: AsList) {
    val open = list.open()
    val color = if (open) Studio.colors.accent else Studio.colors.onSurfaceHigh
    Pressable(
        { list.show(!open) },
        Modifier.semantics { selected = open },
        description = Studio.lexicon.text(P54Words.LIST),
    ) {
        Spacer(
            Modifier.size(SIGN.dp).drawBehind {
                val thick = STROKE.dp.toPx()
                repeat(LINES) { line ->
                    val y = (line + HALF) * size.height / LINES
                    drawCircle(color, thick, Offset(thick, y))
                    drawLine(color, Offset(thick * GAP, y), Offset(size.width, y), thick)
                }
            },
        )
    }
}

private const val SIGN = 24
private const val STROKE = 2
private const val LINES = 3
private const val HALF = 0.5f
private const val GAP = 4
