package studio.apps.chat.info

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.ThreadLabel
import studio.kernel.ThreadId
import studio.ui.phone.plugin.maskedNumber

private const val SIDE = 20
private const val GAP = 12
private const val TOUCH = 48

@Immutable
internal sealed interface ContactInfo {
    data class Known(
        val contact: ThreadLabel,
        val number: String,
        val about: String?,
        val mediaLabel: String,
        val common: InfoSection,
    ) : ContactInfo

    data class Unknown(
        val number: String,
        val unavailable: String,
    ) : ContactInfo
}

@Composable
internal fun contactInfoScreen(
    page: ContactInfo,
    style: RowStyle,
    media: (ThreadId) -> Unit,
) {
    val body = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(SIDE.dp)
    Column(body, Arrangement.spacedBy(GAP.dp)) {
        when (page) {
            is ContactInfo.Unknown -> {
                sectionHeading(maskedNumber(page.number), style)
                BasicText(page.unavailable, style = style.palette.detail)
            }

            is ContactInfo.Known -> {
                infoHead(page.contact, style)
                BasicText(page.number, style = style.palette.detail)
                page.about?.let { BasicText(it, style = style.palette.detail) }
                val button =
                    Modifier.fillMaxWidth().defaultMinSize(minHeight = TOUCH.dp).clickable(role = Role.Button) {
                        media(page.contact.id)
                    }
                Box(button, contentAlignment = Alignment.CenterStart) {
                    BasicText(page.mediaLabel, style = style.palette.title)
                }
                if (page.common.rows.isNotEmpty()) {
                    sectionHeading(page.common.heading, style)
                    page.common.rows.forEach { BasicText(it.text, style = style.palette.detail) }
                }
            }
        }
    }
}
