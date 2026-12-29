package studio.apps.files.find

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

/** One field, and under it where the reader stands. The second line says what is known of pages that are not here. */
@Composable
internal fun findStrip(
    input: TextFieldState,
    view: FindView?,
    step: (Int) -> Unit,
    actions: @Composable RowScope.(FindView) -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(Studio.colors.surface1).padding(horizontal = Studio.dimens.space12)) {
        findField(input)
        if (view != null) {
            result(view, step)
            Row(Modifier.fillMaxWidth(), Arrangement.End) { actions(view) }
        }
    }
}

@Composable
private fun findField(input: TextFieldState) {
    val hint = Studio.lexicon.text(P63Words.FIND_HINT)
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        Icon(Icons.Search, null, Modifier.size(Studio.dimens.space24), Studio.colors.onSurfaceMedium)
        BasicTextField(
            state = input,
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier =
                Modifier.weight(WHOLE).padding(vertical = Studio.dimens.space12).semantics {
                    contentDescription =
                        hint
                },
            textStyle = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh),
            decorator = { field ->
                Box {
                    if (input.text.isEmpty()) Text(hint, color = Studio.colors.onSurfaceMedium)
                    field()
                }
            },
        )
        if (input.text.isNotEmpty()) sign(Icons.Close, P63Words.FIND_CLOSE) { input.clearText() }
    }
}

@Composable
private fun result(
    view: FindView,
    step: (Int) -> Unit,
) {
    val lexicon = Studio.lexicon
    val beyond = lexicon.beyond(view)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.weight(WHOLE).padding(vertical = Studio.dimens.space8).semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
            },
        ) {
            Text(lexicon.standing(view), style = Studio.type.label)
            if (beyond != null) Text(beyond, style = Studio.type.bodySmall, color = Studio.colors.onSurfaceMedium)
        }
        if (view.found.places.size > ONE) {
            sign(Icons.Chevron, P63Words.FIND_PREVIOUS, UP) { step(-ONE) }
            sign(Icons.Chevron, P63Words.FIND_NEXT, DOWN) { step(ONE) }
        }
    }
}

@Composable
private fun sign(
    icon: ImageVector,
    spoken: String,
    turn: Float = NONE,
    press: () -> Unit,
) {
    Pressable(press, description = Studio.lexicon.text(spoken)) {
        Icon(icon, null, Modifier.size(Studio.dimens.space24).rotate(turn), Studio.colors.accent)
    }
}

private const val WHOLE = 1f
private const val ONE = 1
private const val NONE = 0f
private const val DOWN = 90f
private const val UP = -90f
