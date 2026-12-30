package studio.apps.chat.list

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import studio.apps.chat.info.listMenu
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.shell.reportPhoneHeader

private const val TITLE_WEIGHT = 1f
private const val SINGLE = 1

@Composable
internal fun messengerListHeader(
    title: String,
    searchLabel: String,
    search: SearchEntry,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .reportPhoneHeader()
            .padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(TITLE_WEIGHT), style = Studio.type.title, maxLines = SINGLE)
        searchControl(search, SearchScope.All, searchLabel) {
            Icon(Icons.Search, null, tint = if (search.enabled) Studio.colors.accent else Studio.colors.onSurfaceLow)
        }
        listMenu()
    }
}
