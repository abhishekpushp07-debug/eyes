package studio.ui.settings.panel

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import studio.panel.AfterAnswer
import studio.panel.AfterQuestion
import studio.script.model.words.P57AfterWords
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text

/** One question on a screen, one tap each. Shows nothing when there is nothing to ask. */
@Composable
public fun AfterEpisode(state: AfterState) {
    val question = state.question ?: return
    val words = Studio.lexicon
    val d = Studio.dimens
    Column(
        Modifier
            .fillMaxSize()
            .background(Studio.colors.surface0)
            .safeDrawingPadding()
            // Each question begins at its first word, wherever he had scrolled to in the one before.
            .verticalScroll(key(question) { rememberScrollState() })
            .padding(horizontal = d.space24, vertical = d.space32),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = WIDEST.dp), Arrangement.spacedBy(d.space12)) {
            rings(state.done)
            // The next question takes the place of this one, so it has to be said.
            val asked = Modifier.padding(vertical = d.space12).heading().liveRegion(polite = true)
            Text(words.text(PanelKeys.of(question)), asked, Studio.type.title)
            if (question == AfterQuestion.REMEMBER) {
                ownWords(state)
            } else {
                for (answer in AfterAnswer.entries.filter { it.to == question }) {
                    answer(words.text(PanelKeys.of(answer))) { state.choose(answer) }
                }
            }
            QuietButton(words.text(P57AfterWords.AFTER_SKIP), state::skip)
        }
    }
}

/** How far it still is, without a number and without a word. */
@Composable
private fun rings(done: List<Boolean>) {
    val ink = Studio.colors.onSurfaceMedium
    Row(horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space4)) {
        for (past in done) {
            Box(
                Modifier.size(Studio.dimens.space24).drawBehind { if (past) ring(CLOSED, ink) else empty(ink) },
            )
        }
    }
}

@Composable
private fun answer(
    label: String,
    onClick: () -> Unit,
) {
    val d = Studio.dimens
    Pressable(onClick, Modifier.fillMaxWidth()) {
        val face = Modifier.fillMaxWidth().border(d.outline, Studio.colors.outline, Studio.shapes.card)
        Text(label, face.padding(d.space16))
    }
}

@Composable
private fun ownWords(state: AfterState) {
    val words = Studio.lexicon
    val d = Studio.dimens
    val colors = Studio.colors
    val hint = words.text(P57AfterWords.AFTER_HINT)
    BasicTextField(
        state.words,
        Modifier.fillMaxWidth().semantics { contentDescription = hint },
        inputTransformation = InputTransformation { if (length > LONGEST) replace(LONGEST, length, "") },
        textStyle = Studio.type.body.copy(color = colors.onSurfaceHigh),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
        cursorBrush = SolidColor(colors.accent),
        decorator = { field ->
            Box(
                Modifier
                    .heightIn(min = LINES.dp)
                    .border(d.outline, colors.outline, Studio.shapes.card)
                    .background(colors.surface1, Studio.shapes.card)
                    .padding(d.space16),
            ) {
                if (state.words.text.isEmpty()) Text(hint, color = colors.onSurfaceMedium)
                field()
            }
        },
    )
    yesRow(
        words.text(P57AfterWords.WORDS_TICK),
        state.ticked,
        words.text(wordsFate(state.ticked)),
    ) { state.ticked = it }
    PrimaryButton(words.text(P57AfterWords.AFTER_DONE), state::finish, Modifier.fillMaxWidth())
}

/** Where his own words are, said beside them for as long as they are on a screen. */
internal fun wordsFate(ticked: Boolean): String = if (ticked) P57AfterWords.WORDS_GO else P57AfterWords.WORDS_STAY

/** Room for a few sentences: he is asked for one thing and not for a letter. */
private const val LONGEST = 600
private const val LINES = 112
