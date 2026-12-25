package studio.apps.chat.info

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.ThreadLabel
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.phone.plugin.evidenceSource
import studio.ui.phone.plugin.rememberAnswerPrompt

internal const val INFO_AVATAR_DP = 88
private const val INSET = 20
private const val GAP = 12
private const val TOUCH = 48

@JvmInline
internal value class InfoTarget(
    val key: String,
)

@Immutable
internal data class InfoLine(
    val text: String,
    val details: PersistentList<String>,
    val target: InfoTarget?,
    val bookmark: InfoTarget? = target,
) {
    constructor(
        text: String,
        details: List<String> = emptyList(),
        target: InfoTarget? = null,
        bookmark: InfoTarget? = target,
    ) : this(text, details.toPersistentList(), target, bookmark)
}

@Immutable
internal data class InfoSection(
    val heading: String,
    val rows: PersistentList<InfoLine>,
) {
    constructor(heading: String, rows: List<InfoLine>) : this(heading, rows.toPersistentList())
}

/** Input contains only rows revealed at this point, with names and timestamps already localized. */
@Immutable
internal data class GroupInfo(
    val group: ThreadLabel,
    val creation: String,
    val description: String?,
    val sections: PersistentList<InfoSection>,
    val targets: HeaderTargets?,
) {
    constructor(
        group: ThreadLabel,
        creation: String,
        description: String?,
        sections: List<InfoSection>,
        targets: HeaderTargets? = null,
    ) : this(group, creation, description, sections.toPersistentList(), targets)
}

@Immutable
internal data class HeaderTargets(
    val creation: InfoTarget,
    val description: InfoTarget?,
)

@Stable
internal class InfoActions(
    val read: () -> Unit,
    val answer: ((InfoTarget) -> Unit)? = null,
)

@Composable
internal fun groupInfoScreen(
    page: GroupInfo,
    style: RowStyle,
    scroll: ScrollState,
    actions: InfoActions,
    search: (@Composable () -> Unit)? = null,
) {
    val read by rememberUpdatedState(actions.read)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(page.group.id, scroll, lifecycle) {
        snapshotFlow { scroll.maxValue != Int.MAX_VALUE && scroll.value == scroll.maxValue }
            .combine(lifecycle.currentStateFlow) { bottom, state -> bottom && state == Lifecycle.State.RESUMED }
            .first { it }
        read()
    }
    key(page) {
        confirmedInfo(actions.answer, page::preview) { answer ->
            groupInfoContent(page, style, InfoActions(actions.read, answer), Modifier.verticalScroll(scroll), search)
        }
    }
}

private fun GroupInfo.preview(target: InfoTarget): String? {
    if (target == targets?.creation) return creation
    if (target == targets?.description) return description
    return sections.firstNotNullOfOrNull { section -> section.rows.firstOrNull { it.target == target }?.text }
}

/** The read-only clock does not install a selection. A filter or question change retires an open one. */
@Composable
internal fun confirmedInfo(
    submit: ((InfoTarget) -> Unit)?,
    preview: (InfoTarget) -> String?,
    content: @Composable (((InfoTarget) -> Unit)?) -> Unit,
) {
    if (submit == null) {
        content(null)
        return
    }
    key(submit) {
        val prompt = rememberAnswerPrompt()
        Column {
            prompt.Show()
            content { target ->
                preview(target)?.let { text -> prompt.select(text) { submit(target) } }
            }
        }
    }
}

@Composable
internal fun groupInfoContent(
    page: GroupInfo,
    style: RowStyle,
    actions: InfoActions,
    modifier: Modifier = Modifier,
    search: (@Composable () -> Unit)? = null,
) {
    val anchored = if (LocalInfoSave.current == null) modifier else modifier.evidenceSource(page.group.id)
    Column(anchored.fillMaxWidth().padding(INSET.dp), Arrangement.spacedBy(GAP.dp)) {
        Box(Modifier.fillMaxWidth()) {
            infoHead(page.group, style)
            if (search != null) Box(Modifier.align(Alignment.TopEnd)) { search() }
        }
        infoDetail(page.creation, page.targets?.creation, style, actions.answer)
        page.description?.let { infoDetail(it, page.targets?.description, style, actions.answer) }
        for (section in page.sections) {
            if (section.rows.isNotEmpty()) {
                sectionHeading(section.heading, style)
                section.rows.forEach { infoLine(it, style, actions.answer) }
            }
        }
    }
}

@Composable
internal fun infoHead(
    label: ThreadLabel,
    style: RowStyle,
) {
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(GAP.dp), Alignment.CenterHorizontally) {
        Box(Modifier.size(INFO_AVATAR_DP.dp).clip(style.shape)) { style.avatar(label) }
        sectionHeading(label.title, style)
    }
}

@Composable
internal fun sectionHeading(
    text: String,
    style: RowStyle,
) {
    BasicText(text, Modifier.semantics { heading() }, style = style.palette.title)
}

@Composable
private fun infoDetail(
    text: String,
    target: InfoTarget?,
    style: RowStyle,
    answer: ((InfoTarget) -> Unit)?,
) {
    BasicText(text, Modifier.fillMaxWidth().answerable(target, answer), style = style.palette.detail)
}

@Composable
private fun Modifier.answerable(
    target: InfoTarget?,
    answer: ((InfoTarget) -> Unit)?,
    bookmark: InfoTarget? = target,
): Modifier {
    val save = LocalInfoSave.current
    val use = if (answer != null && target != null) Studio.lexicon.text(LexKeys.EVIDENCE_USE) else null
    val button = defaultMinSize(minHeight = TOUCH.dp)
    if (save != null && bookmark != null) {
        return button.combinedClickable(
            role = Role.Button,
            onClickLabel = use,
            onLongClickLabel = Studio.lexicon.text(LexKeys.EVIDENCE_SAVE),
            onLongClick = { save(bookmark) },
            onClick = { if (answer != null && target != null) answer(target) else save(bookmark) },
        )
    }
    return if (answer != null && target != null) {
        button.clickable(role = Role.Button, onClickLabel = use) { answer(target) }
    } else {
        focusSource(bookmark)
    }
}

@Composable
internal fun infoLine(
    line: InfoLine,
    style: RowStyle,
    answer: ((InfoTarget) -> Unit)?,
) {
    val row = Modifier.fillMaxWidth().defaultMinSize(minHeight = TOUCH.dp)
    Column(row.answerable(line.target, answer, line.bookmark), verticalArrangement = Arrangement.Center) {
        BasicText(line.text, style = style.palette.title)
        line.details.forEach { BasicText(it, style = style.palette.detail) }
    }
}
