package studio.ui.settings.panel

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import studio.script.model.words.P57Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.Text

/** The first second of the panel: a letter to one person. [enter] is called when he has seen the seal open. */
@Composable
public fun DoorScreen(
    /** The name of the title, as its own words say it. */
    title: String,
    state: DoorState,
    /** He was in before, and this phone can no longer read his key. */
    keyLost: Boolean = false,
    enter: () -> Unit,
) {
    val d = Studio.dimens
    val scope = rememberCoroutineScope()
    val promise = remember { BringIntoViewRequester() }
    LaunchedEffect(state.step) {
        if (state.step != DoorStep.OPEN) return@LaunchedEffect
        delay(SEEN_MS)
        enter()
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(Studio.colors.surface0)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = d.space24, vertical = d.space32),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = WIDEST.dp), Arrangement.spacedBy(d.space24)) {
            letter(title, keyLost)
            yeses(state, promise)
            code(state)
            foot(state) {
                scope.launch {
                    state.knock()
                    // On a small phone it stands far above the button, and he would only see that nothing happens.
                    if (state.wantsPromise) promise.bringIntoView()
                }
            }
        }
    }
}

@Composable
private fun letter(
    title: String,
    keyLost: Boolean,
) {
    val words = Studio.lexicon
    val d = Studio.dimens
    // One stop for a screen reader: a letter is read through, not walked through.
    Column(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(d.space16)) {
        Text(title, style = Studio.type.label, color = Studio.colors.accent)
        Text(words.text(P57Words.DOOR_HEAD), Modifier.heading(), Studio.type.title)
        for (sentence in PanelKeys.doorLetter) Text(words.text(sentence), style = Studio.type.narration)
        if (keyLost) Text(words.text(P57Words.DOOR_KEY), style = Studio.type.narration)
    }
}

@Composable
private fun yeses(
    state: DoorState,
    promise: BringIntoViewRequester,
) {
    val words = Studio.lexicon
    val between = Arrangement.spacedBy(Studio.dimens.space4)
    Column(verticalArrangement = between) {
        Column(Modifier.bringIntoViewRequester(promise), between) {
            yesRow(words.text(P57Words.YES_PROMISE), state.promise) { state.promise = it }
            if (state.wantsPromise) {
                // It stands under the sentence of the promise and not under its ring.
                Box(Modifier.padding(start = Studio.dimens.space24 + Studio.dimens.space12)) {
                    aside(words.text(P57Words.DOOR_PROMISE), wrong = true)
                }
            }
        }
        countsRow(state.counts) { state.counts = it }
    }
}

@Composable
private fun code(state: DoorState) {
    val words = Studio.lexicon
    val d = Studio.dimens
    val colors = Studio.colors
    val label = words.text(P57Words.CODE_NAME)
    val says = state.says
    val wrong = state.wantsCode || says == CodeSays.Slip || says == CodeSays.NotThere || says == CodeSays.OtherBuild
    val line = if (wrong) colors.danger else colors.outline
    Column(verticalArrangement = Arrangement.spacedBy(d.space8)) {
        Text(label, style = Studio.type.label, color = colors.onSurfaceMedium)
        BasicTextField(
            state.typed,
            Modifier.fillMaxWidth().semantics { contentDescription = label },
            inputTransformation = state.tidy,
            textStyle = Studio.type.body.copy(color = colors.onSurfaceHigh, fontFamily = FontFamily.Monospace),
            keyboardOptions = keyboard,
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(colors.accent),
            decorator = { field ->
                Box(
                    Modifier
                        .heightIn(min = d.minTouchTarget)
                        .background(colors.surface1, Studio.shapes.card)
                        .border(
                            d.outline,
                            line,
                            Studio.shapes.card,
                        ).padding(horizontal = d.space16, vertical = d.space12),
                    Alignment.CenterStart,
                ) { field() }
            },
        )
        val sentence = says.sentence()
        // Counting down at every sign would talk over the keyboard.
        val spoken = if (says == CodeSays.Whole) "$sentence ${state.spoken}" else sentence
        aside(sentence, wrong, spoken, aloud = says !is CodeSays.More)
    }
}

@Composable
private fun CodeSays.sentence(): String {
    val words = Studio.lexicon
    return if (this is CodeSays.More) {
        words.text(
            PanelKeys.of(this),
            "count" to signs.toString(),
        )
    } else {
        words.text(PanelKeys.of(this))
    }
}

/** A sentence at the place it is about. */
@Composable
private fun aside(
    sentence: String,
    wrong: Boolean,
    spoken: String = sentence,
    aloud: Boolean = true,
) {
    val said = Modifier.semantics { contentDescription = spoken }
    Text(
        sentence,
        if (aloud) said.liveRegion(polite = true) else said,
        Studio.type.bodySmall,
        if (wrong) Studio.colors.danger else Studio.colors.onSurfaceMedium,
    )
}

/** The button gives its place to the seal, so he sees it checked where he touched. */
@Composable
private fun foot(
    state: DoorState,
    knock: () -> Unit,
) {
    val words = Studio.lexicon
    val d = Studio.dimens
    val step = state.step
    if (step == DoorStep.SHUT) {
        PrimaryButton(words.text(P57Words.DOOR_ENTER), knock, Modifier.fillMaxWidth())
        return
    }
    val ink = Studio.colors.accent
    val closed = animateFloatAsState(if (step == DoorStep.OPEN) OPEN else CLOSED, Studio.motion.screenSleep.spec)
    Row(
        Modifier.fillMaxWidth().heightIn(min = d.minTouchTarget),
        Arrangement.spacedBy(d.space12, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(d.space24).drawBehind { ring(closed.value, ink) })
        val key = if (step == DoorStep.OPEN) P57Words.DOOR_OPEN else P57Words.DOOR_OPENING
        Text(words.text(key), Modifier.liveRegion(polite = true), Studio.type.label)
    }
}

private val keyboard =
    KeyboardOptions(KeyboardCapitalization.Characters, autoCorrectEnabled = false, KeyboardType.Ascii, ImeAction.Done)

/** Long enough to read two words and see the ring open. */
private const val SEEN_MS = 700L
