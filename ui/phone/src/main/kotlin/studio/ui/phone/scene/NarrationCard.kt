package studio.ui.phone.scene

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList

private const val MARGIN_DP = 16
private const val INSET_DP = 12
private const val FIRST = 0
private const val RULE_DP = 1

/** The caller supplies only revealed text, shared by the timeline and other plugins. */
@Composable
public fun narrationCard(
    beats: ImmutableList<String>,
    body: TextStyle,
    surface: Color,
    rule: Color,
) {
    if (beats.isEmpty()) return
    val prose = body.copy(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic)
    Column(Modifier.fillMaxWidth().padding(horizontal = MARGIN_DP.dp).background(surface)) {
        beats.forEachIndexed { index, beat ->
            if (index != FIRST) Box(Modifier.fillMaxWidth().height(RULE_DP.dp).background(rule))
            BasicText(beat, Modifier.padding(INSET_DP.dp), style = prose)
        }
    }
}

@Composable
public fun playerActionLine(
    text: String,
    label: TextStyle,
) {
    BasicText(
        text,
        Modifier.fillMaxWidth().padding(horizontal = MARGIN_DP.dp),
        style = label.copy(textAlign = TextAlign.End),
    )
}
