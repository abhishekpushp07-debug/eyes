package studio.apps.evidence.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import studio.apps.evidence.board.PinSource
import studio.apps.evidence.card.CardSize
import studio.apps.evidence.card.PinCard
import studio.apps.evidence.card.PinCardData
import studio.apps.evidence.card.PinThumbnail
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.SecondaryButton
import studio.ui.kit.components.Text

@Stable
internal data class DetailActions(
    val back: () -> Unit,
    val showSource: ((PinSource) -> Unit)? = null,
    val rename: ((String) -> Boolean)? = null,
    val remove: ((String) -> Unit)? = null,
    val model: (@Composable (String) -> Unit)? = null,
)

@Composable
internal fun PinDetailView(
    detail: PinDetail,
    actions: DetailActions,
    image: PinThumbnail? = null,
    destinations: @Composable () -> Unit = {},
) {
    val words = Studio.lexicon
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Studio.dimens.space16),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        QuietButton(words.text(LexKeys.CHAT_BACK), actions.back)
        PinCard(PinCardData.from(detail.pin), CardSize.Full, thumbnail = image)
        if (detail.savedAt.isNotBlank()) {
            Text(detail.savedAt, style = Studio.type.label, color = Studio.colors.onSurfaceMedium)
        }
        if (detail.pin.description.isNotBlank()) Text(detail.pin.description)
        if (detail.shownTo.isNotEmpty()) {
            Text(words.text(LexKeys.EVIDENCE_SHOWN_TO), style = Studio.type.header)
            for (name in detail.shownTo) Text(name)
        }
        actions.showSource?.let { source ->
            SecondaryButton(words.text(LexKeys.EVIDENCE_SOURCE), { detail.showSource(source) })
        }
        detail.modelKey?.let { actions.model?.invoke(it) }
        destinations()
        if (detail.removable) {
            actions.rename?.let { edit -> Rename(detail, edit) }
            actions.remove?.let { drop ->
                QuietButton(words.text(LexKeys.EVIDENCE_REMOVE), { detail.remove(drop) })
            }
        }
    }
}

@Composable
private fun Rename(
    detail: PinDetail,
    rename: (String) -> Boolean,
) {
    val title = detail.pin.title
    val label = Studio.lexicon.text(LexKeys.EVIDENCE_RENAME)
    var editing by remember(detail.pin.key) { mutableStateOf(false) }
    if (editing) {
        val field = rememberTextFieldState(title)
        BasicTextField(
            state = field,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(Studio.colors.surface2, Studio.shapes.card)
                    .padding(Studio.dimens.space16)
                    .semantics { contentDescription = label },
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh),
            cursorBrush = SolidColor(Studio.colors.accent),
        )
        PrimaryButton(Studio.lexicon.text(LexKeys.DECISION_CONFIRM), {
            if (rename(field.text.toString())) editing = false
        })
    } else {
        QuietButton(label, { editing = true })
    }
}
