package studio.apps.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import studio.apps.social.feed.Signed
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.shell.reportPhoneHeader

private const val FULL = 1f
private const val SINGLE = 1

/** The way back, and whose page it is. The bar of every page that lies over the feed. */
@Composable
internal fun PageBar(
    words: SocialWords,
    leave: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val size = Studio.dimens
    Row(
        Modifier
            .fillMaxWidth()
            .reportPhoneHeader()
            .padding(start = size.space4, end = size.space16, top = size.space8, bottom = size.space8),
        Arrangement.spacedBy(size.space8),
        Alignment.CenterVertically,
    ) {
        Pressable(leave, description = words[P63Words.BACK]) { Icon(Icons.Back, null, tint = Studio.colors.accent) }
        content()
    }
}

/** The name first, then when it was: on one line of letters, or under each other where they are large. */
@Composable
internal fun RowScope.SignedLine(by: Signed) {
    FlowRow(Modifier.weight(FULL), Arrangement.spacedBy(Studio.dimens.space8)) {
        val name = Modifier.alignByBaseline().heading()
        Text(by.from.name, name, Studio.type.header, maxLines = SINGLE)
        Text(by.minute, Modifier.alignByBaseline(), Studio.type.mono, Studio.colors.onSurfaceMedium, SINGLE)
    }
}

/** The name of the app over its first page. */
@Composable
internal fun TitleBar(
    title: String,
    content: @Composable RowScope.() -> Unit = {},
) {
    val size = Studio.dimens
    Row(
        Modifier
            .fillMaxWidth()
            .reportPhoneHeader()
            .padding(start = size.space16, end = size.space4, top = size.space8, bottom = size.space8)
            .heightIn(min = size.minTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(FULL).heading(), Studio.type.title, maxLines = SINGLE)
        content()
    }
}
