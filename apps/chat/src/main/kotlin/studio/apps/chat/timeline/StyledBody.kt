package studio.apps.chat.timeline

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration

internal data class StyledBody(
    val text: AnnotatedString,
    val description: String,
)

internal fun styleBody(
    body: String,
    spans: List<MessageSpan>,
    accent: Color,
): StyledBody {
    val description = StringBuilder(body)
    val text =
        buildAnnotatedString {
            append(body)
            for (range in spans) {
                val style =
                    when (range) {
                        is MessageSpan.Mention -> {
                            SpanStyle(color = accent, fontWeight = if (range.bold) FontWeight.Bold else null)
                        }

                        is MessageSpan.InertLink -> {
                            description.append(", ").append(range.label)
                            SpanStyle(color = accent, textDecoration = TextDecoration.Underline)
                        }
                    }
                addStyle(style, range.start, range.endExclusive)
            }
        }
    return StyledBody(text, description.toString())
}
