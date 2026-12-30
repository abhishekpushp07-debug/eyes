package studio.apps.casefile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import studio.engine.query.CaseFile
import studio.engine.query.CaseFile.MomentKind
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.LexKeys
import studio.script.model.words.P72Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppRoute

/** What a finger can do on a page. */
@Stable
internal class LeafHands(
    val back: () -> Unit = {},
    val turn: (Leaf) -> Unit = {},
    val day: (StoryDate) -> Unit = {},
    val follow: (AppRoute) -> Unit = {},
)

/** One page on top of the first. What he can do with it stands at the foot, where his thumb is. */
@Composable
internal fun Page(
    back: () -> Unit,
    foot: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val edge = Studio.dimens.space16
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        Back(back)
        Column(
            Modifier
                .weight(FULL)
                .verticalScroll(rememberScrollState())
                .padding(start = edge, end = edge, bottom = edge),
            Arrangement.spacedBy(Studio.dimens.space12),
            content = content,
        )
        foot()
    }
}

@Composable
internal fun Back(back: () -> Unit) {
    Pressable(back, description = Studio.lexicon.text(LexKeys.CHAT_BACK)) { Icon(Icons.Back, null) }
}

/** One line of the file with its mark, as a sheet of paper. Without [open] it is only read. */
@Composable
internal fun PaperLine(
    kind: MomentKind?,
    label: String,
    words: String,
    open: (() -> Unit)?,
) {
    val tap = if (open == null) Modifier else Modifier.clickable(role = Role.Button, onClick = open)
    Row(
        Modifier
            .fillMaxWidth()
            .paper()
            .then(tap)
            .heightIn(min = Studio.dimens.minTouchTarget)
            .padding(Studio.dimens.space12),
        Arrangement.spacedBy(Studio.dimens.space12),
        Alignment.CenterVertically,
    ) {
        Icon(kind?.mark ?: Icons.Clock, null, Modifier.size(MARK_SIZE.dp), ink(SOFT))
        Column(Modifier.weight(FULL)) {
            Text(label, style = Studio.type.bodySmall, color = ink(SOFT))
            Text(words, style = Studio.type.body, color = ink(FULL))
        }
    }
}

@Composable
internal fun ExhibitLine(
    exhibit: CaseFile.Exhibit,
    open: () -> Unit,
) = PaperLine(MomentKind.FOUND, numbered(exhibit.number), exhibit.title, open)

@Composable
internal fun numbered(number: Int): String = Studio.lexicon.text(P72Words.NUMBER, "number" to number.toString())

/** From whom and when, as far as it is known. */
@Composable
internal fun CaseFile.whence(
    from: String?,
    at: StoryInstant?,
): String {
    val lex = Studio.lexicon
    val day = days.firstOrNull { it.date == at?.date }?.number
    val number = day?.let { lex.text(P72Words.DAY, "number" to it.toString()) }
    return listOfNotNull(from, number, at?.date?.format()).joinToString(lex.text(LexKeys.MEDIA_SEPARATOR))
}

private const val FULL = 1f
private const val SOFT = 0.7f
private const val MARK_SIZE = 20
