package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.apps.chat.composer.CHAT_TARGET_DP
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.shell.PageBackHandler
import studio.ui.phone.shell.reportPhoneHeader

private const val REST = 1f

/** A page of this app over another one. What lies below keeps its place and is neither touched nor read out. */
@Composable
internal fun pageOver(
    close: () -> Unit,
    page: (@Composable () -> Unit)?,
    below: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Box(if (page == null) Modifier else Modifier.clearAndSetSemantics {}) { below() }
        if (page != null) {
            PageBackHandler(close)
            page()
        }
    }
}

/** One line that says where the player is, as long as it needs to be, and the way back. */
@Composable
internal fun titledPage(
    line: String,
    back: String,
    close: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val page = Modifier.fillMaxSize().background(Studio.colors.surface0)
    // Without its own input the page would let touches through to what lies below.
    Column(page.pointerInput(Unit) {}.semantics { paneTitle = line }) {
        titleLine(line, back, close, Modifier.reportPhoneHeader())
        content()
    }
}

@Composable
internal fun titleLine(
    line: String,
    back: String,
    close: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val size = Studio.dimens
    Row(
        Modifier.fillMaxWidth().then(modifier).padding(end = size.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val button = Modifier.size(CHAT_TARGET_DP.dp).clickable(role = Role.Button, onClick = close)
        Box(button.semantics { contentDescription = back }, contentAlignment = Alignment.Center) {
            Icon(Icons.Back, null)
        }
        val title = Modifier.weight(REST).padding(vertical = size.space8).semantics { heading() }
        Text(line, title, style = Studio.type.body)
    }
}
