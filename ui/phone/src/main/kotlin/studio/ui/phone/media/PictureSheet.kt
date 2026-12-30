package studio.ui.phone.media

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import studio.script.model.story.PictureFacts.Field
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.AnswerPrompt
import studio.ui.phone.plugin.rememberAnswerPrompt

/**
 * What a picture file says about itself: the same five lines in the photos app and in the viewer of a chat.
 * The caller remembers [answers] for as long as the question they belong to.
 */
@Composable
public fun pictureSheet(
    state: PictureSheetState,
    modifier: Modifier = Modifier,
    answers: SheetAnswers = Silent,
) {
    // It stands above the answers. They are made anew when he comes back, and the question is still the same.
    val asked = rememberSaveable(saver = AskedLine.saver) { AskedLine() }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val typed = Studio.type.mono.fontSize
        val em = with(LocalDensity.current) { typed.toDp() }
        val beside = labelsBeside(maxWidth.value, em.value)
        Column(verticalArrangement = Arrangement.spacedBy(Studio.dimens.space4)) {
            key(state.lines, answers) { sheetLines(state, answers, beside, asked) }
            // A quiet button keeps room around its words. Without it they stand under the title like the labels.
            val edge = Modifier.offset(x = -Studio.dimens.space16)
            for (origin in state.origins) QuietButton(origin.label, origin.open, edge)
        }
    }
}

@Composable
private fun sheetLines(
    state: PictureSheetState,
    answers: SheetAnswers,
    beside: Boolean,
    asked: AskedLine,
) {
    val prompt = rememberAnswerPrompt()
    var chosen by remember { mutableStateOf<Field?>(null) }
    var presses by remember { mutableIntStateOf(NONE) }
    val left = remember { asked.field(answers.asks) }
    val inset = if (state.lines.any { answers.press(it) != null }) Studio.dimens.space12 else Dp.Hairline
    for (line in state.lines) {
        // The two moments stand together, whatever they say. What belongs to the file follows after a breath.
        if (line.field == Field.DEVICE) Spacer(Modifier.height(Studio.dimens.space4))
        val press = answers.press(line)
        val mark = prompt.visible && chosen == line.field
        val choose =
            press?.let {
                rememberChoice(line, prompt, it) {
                    chosen = line.field
                    presses++
                }
            }
        if (choose != null && line.field == left) LaunchedEffect(Unit) { choose() }
        sheetLine(line, beside, inset, if (choose == null) Modifier else lineButton(mark, choose))
    }
    val open = chosen.takeIf { prompt.visible }
    LaunchedEffect(open) { if (chosen != null) asked.hold(answers.asks, open) }
    if (prompt.visible) onceMore(prompt, presses)
}

/** In large letters on a small glass this row comes below the edge, and nothing would say so. Each press brings it up. */
@Composable
private fun onceMore(
    prompt: AnswerPrompt,
    presses: Int,
) {
    val row = remember { BringIntoViewRequester() }
    LaunchedEffect(presses) {
        withFrameNanos {}
        row.bringIntoView()
    }
    Box(Modifier.bringIntoViewRequester(row)) { prompt.Show() }
}

/** The line that the phone has asked about, until he has said yes or gone Back. Only names are saved. */
private class AskedLine {
    private var held = emptyList<String>()

    /** Null: nothing was asked, or it was another question or another picture. */
    fun field(asks: String?): Field? =
        Field.entries.find { held.isNotEmpty() && held.first() == asks && held.last() == it.wire }

    fun hold(
        asks: String?,
        field: Field?,
    ) {
        held = if (asks == null || field == null) emptyList() else listOf(asks, field.wire)
    }

    companion object {
        val saver = Saver<AskedLine, ArrayList<String>>({ ArrayList(it.held) }, { AskedLine().apply { held = it } })
    }
}

/** The press only offers. The row below the lines asks once before anything leaves the sheet. */
@Composable
private fun rememberChoice(
    line: SheetLine,
    prompt: AnswerPrompt,
    press: () -> Boolean,
    choose: () -> Unit,
): () -> Unit {
    val words = Studio.lexicon
    val preview =
        remember(line, words) {
            words.text(P58Words.LINE, "label" to line.label, "value" to line.value.orEmpty().trim())
        }
    return {
        choose()
        prompt.select(preview) { if (!press()) return@select }
    }
}

/** Every recorded line looks the same while a question waits. Only the finger makes a difference. */
@Composable
private fun lineButton(
    chosen: Boolean,
    choose: () -> Unit,
): Modifier {
    val colors = Studio.colors
    val edge = if (chosen) Studio.dimens.space2 else Studio.dimens.outline
    val shape = Studio.shapes.card
    return Modifier
        .clip(shape)
        .background(if (chosen) colors.surface3 else colors.surface1)
        .border(edge, if (chosen) colors.accent else colors.outline, shape)
        .clickable(role = Role.Button, onClick = choose)
        .semantics { selected = chosen }
}

@Composable
private fun sheetLine(
    line: SheetLine,
    beside: Boolean,
    inset: Dp,
    face: Modifier,
) {
    val size = Studio.dimens
    val row =
        Modifier
            .fillMaxWidth()
            .then(face)
            .heightIn(min = size.minTouchTarget)
            .padding(horizontal = inset, vertical = size.space8)
            .semantics(mergeDescendants = true) {}
    Box(row, contentAlignment = Alignment.CenterStart) {
        if (beside) {
            Row(horizontalArrangement = Arrangement.spacedBy(size.space12)) {
                sheetLabel(line, Modifier.weight(LABEL).alignByBaseline())
                sheetValue(line, Modifier.weight(VALUE).alignByBaseline())
            }
        } else {
            Column {
                sheetLabel(line, Modifier)
                sheetValue(line, Modifier)
            }
        }
    }
}

@Composable
private fun sheetLabel(
    line: SheetLine,
    modifier: Modifier,
) {
    Text(line.label, modifier, Studio.type.bodySmall, Studio.colors.onSurfaceMedium)
}

/** The file speaks in typed letters. Where it is silent the phone says so, quietly and in its own voice. */
@Composable
private fun sheetValue(
    line: SheetLine,
    modifier: Modifier,
) {
    val value = line.value
    if (value == null) {
        val unknown = Studio.lexicon.text(P58Words.UNKNOWN)
        Text(unknown, modifier, Studio.type.bodySmall, Studio.colors.onSurfaceLow)
    } else {
        Text(value, modifier, Studio.type.mono)
    }
}

private val Silent = SheetAnswers()
private const val NONE = 0
private const val LABEL = 1f
private const val VALUE = 2f
