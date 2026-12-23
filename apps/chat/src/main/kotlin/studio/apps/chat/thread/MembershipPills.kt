package studio.apps.chat.thread

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import studio.kernel.Lexicon

private const val CORNER = 14
private const val SIDE = 12
private const val VERTICAL = 6

internal enum class MembershipKind { CREATED, ADDED, ADDED_YOU, REMOVED, LEFT, JOINED }

internal data class MembershipLine(
    val kind: MembershipKind,
    val actor: String,
    val target: String = "",
)

internal class MembershipWords(
    private val lexicon: Lexicon,
    private val key: (MembershipKind) -> String,
) {
    fun text(event: MembershipLine): String =
        lexicon.text(key(event.kind), "actor" to event.actor, "target" to event.target)
}

@Composable
internal fun membershipPill(
    event: MembershipLine,
    words: MembershipWords,
    style: TextStyle,
    surface: Color,
) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val pill =
            Modifier.background(surface, RoundedCornerShape(CORNER.dp)).padding(SIDE.dp, VERTICAL.dp)
        BasicText(words.text(event), pill, style = style.copy(textAlign = TextAlign.Center))
    }
}
