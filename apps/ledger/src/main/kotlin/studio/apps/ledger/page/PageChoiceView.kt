package studio.apps.ledger.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

@Composable
internal fun <Option> renderPageChoice(
    card: PageChoice<Option>,
    label: (Option) -> String,
    body: TextStyle,
    paper: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Column(Modifier.fillMaxWidth().background(paper).padding(PADDING.dp)) {
            BasicText(card.prompt, style = body)
            for (row in card.rows) {
                val optionStyle =
                    if (row.struckThrough) {
                        body.copy(
                            textDecoration = TextDecoration.LineThrough,
                        )
                    } else {
                        body
                    }
                val activate =
                    if (card.readOnly) {
                        Modifier
                    } else {
                        Modifier.clickable(enabled = !row.struckThrough, role = Role.Button) {
                            card.activate(row.option)
                        }
                    }
                BasicText(
                    text = label(row.option),
                    style = optionStyle,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = MINIMUM.dp)
                            .then(activate)
                            .padding(vertical = PADDING.dp),
                )
            }
        }
        card.narration?.let { BasicText(it, style = body) }
    }
}

private const val PADDING = 12
private const val MINIMUM = 48
