package studio.surfaces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import studio.script.model.LexKeys
import studio.surfaces.card.HeavyChoice
import studio.surfaces.card.RetryFeedback
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalSheetRoom
import studio.ui.kit.components.MoreBelow
import studio.ui.kit.components.OptionChip
import studio.ui.kit.components.QuietButton
import studio.ui.phone.plugin.SurfaceStyle

internal data class CardAppearance(
    val heading: TextStyle,
    val body: TextStyle,
    val quiet: TextStyle,
    val accent: Color,
    val confirm: String,
)

internal data class CardInput(
    val heavy: Boolean,
    val accessible: Boolean,
    val reduceMotion: Boolean,
    val hint: (() -> Unit)? = null,
    val holdPulse: (Float) -> Unit,
) {
    val needsConfirm: Boolean get() = heavy && (accessible || reduceMotion)
}

private const val HIT = 48
private const val INSET = 12
private const val GAP = 8
private const val MARK = 20
private const val PULSE_STEPS = 3
private const val FIRST_STEP = 0
private const val IDLE = 0f
private const val TOP = -90f
private const val TURN = 360f
private const val STROKE = 2
private const val ONE_COLUMN = 1
private const val HALVES = 2

/** Presented inside the host's sheet or scene. The enclosing scope changes with the pending interaction. */
@Composable
internal fun mountedCardView(
    card: MountedCard,
    style: SurfaceStyle,
    appearance: CardAppearance,
    input: CardInput,
    modifier: Modifier = Modifier,
) {
    key(card) {
        val size = if (style == SurfaceStyle.Full) modifier.fillMaxSize() else modifier.fillMaxWidth()
        var selected by remember(input.heavy, input.accessible, input.reduceMotion) { mutableStateOf<Int?>(null) }
        val rows = card.rows
        val scroll = if (style == SurfaceStyle.Full) size.verticalScroll(rememberScrollState()) else size
        Column(scroll.padding(INSET.dp), Arrangement.spacedBy(GAP.dp)) {
            card.prompt.label?.let { BasicText(it, style = appearance.quiet) }
            question(card.prompt.text, appearance.heading)
            Column(
                Modifier.semantics { collectionInfo = CollectionInfo(rows.size, ONE_COLUMN) },
                verticalArrangement = Arrangement.spacedBy(GAP.dp),
            ) {
                for (row in rows) {
                    key(row.id) {
                        val commit: () -> Unit = {
                            selected = null
                            card.choose(row.id)
                        }
                        val twoTaps = input.needsConfirm
                        val action =
                            if (twoTaps) {
                                { selected = row.id }
                            } else {
                                commit
                            }
                        choiceRow(row.text, row.enabled, appearance, input, action)
                        if (twoTaps && selected == row.id && row.enabled) {
                            confirmButton(appearance, commit)
                        }
                    }
                }
            }
            hintLink(input, card)
        }
    }
}

/** In a sheet a long question scrolls by itself, so that the first answer is always in sight. */
@Composable
private fun question(
    text: String,
    style: TextStyle,
) {
    val words = Modifier.semantics { heading() }
    val room = LocalSheetRoom.current
    if (!room.isSpecified) return BasicText(text, words, style = style)
    val scroll = rememberScrollState()
    Box {
        BasicText(text, words.heightIn(max = room / HALVES).verticalScroll(scroll), style = style)
        MoreBelow(scroll, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun hintLink(
    input: CardInput,
    card: MountedCard,
) {
    val link = input.hint
    if (link != null && RetryFeedback.forOption(false, card.rows.count { !it.enabled }, true).hintVisible) {
        QuietButton(Studio.lexicon.text(LexKeys.HINT_LINK), link)
    }
}

@Composable
private fun choiceRow(
    text: String,
    enabled: Boolean,
    appearance: CardAppearance,
    input: CardInput,
    activate: () -> Unit,
) {
    val hold = enabled && input.heavy && !input.accessible && !input.reduceMotion
    if (!hold) {
        OptionChip(text, activate, tried = !enabled)
        return
    }
    var progress by remember(hold) { mutableFloatStateOf(IDLE) }
    val latest by rememberUpdatedState(activate)
    val pulse by rememberUpdatedState(input.holdPulse)
    val action = Modifier.holdChoice({ progress = it }, { pulse(it) }, { latest() })
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = HIT.dp)
            .then(action)
            .padding(INSET.dp),
        horizontalArrangement = Arrangement.spacedBy(GAP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(MARK.dp)) {
            val width = STROKE.dp.toPx()
            drawCircle(appearance.accent, radius = width)
            drawArc(appearance.accent, TOP, TURN * progress, false, style = Stroke(width))
        }
        BasicText(text, style = appearance.body)
    }
}

private fun Modifier.holdChoice(
    draw: (Float) -> Unit,
    pulse: (Float) -> Unit,
    commit: () -> Unit,
): Modifier =
    pointerInput(Unit) {
        detectTapGestures(onPress = {
            coroutineScope {
                val task =
                    launch {
                        val start = withFrameMillis { it }
                        val hold = HeavyChoice<Unit>(false)
                        hold.begin(Unit, start)
                        var finished = false
                        var lastPulse = FIRST_STEP
                        while (!finished) {
                            val frame = withFrameMillis { it }
                            val fraction = hold.progress(Unit, frame)
                            draw(fraction)
                            val step = (fraction * PULSE_STEPS).toInt()
                            if (step > lastPulse) {
                                pulse(fraction)
                                lastPulse = step
                            }
                            hold.tick(Unit, frame) {
                                finished = true
                                commit()
                            }
                        }
                    }
                try {
                    tryAwaitRelease()
                } finally {
                    task.cancel()
                    draw(IDLE)
                }
            }
        })
    }

@Composable
private fun confirmButton(
    appearance: CardAppearance,
    commit: () -> Unit,
) {
    BasicText(
        appearance.confirm,
        Modifier
            .heightIn(min = HIT.dp)
            .clickable(role = Role.Button, onClick = commit)
            .padding(INSET.dp),
        style = appearance.body,
    )
}
