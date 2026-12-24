package studio.apps.ledger.page

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import kotlinx.collections.immutable.PersistentList
import studio.ui.kit.Studio
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.TypeTokens

/** The handwritten line keeps the notebook's scale and system fallback in every script. */
internal fun notebookInk(
    colors: ColorTokens,
    type: TypeTokens,
): PageInk {
    val prose = type.narration.copy(color = colors.onPaper, fontStyle = FontStyle.Italic)
    val handwriting = type.narration.copy(color = colors.onPaper, fontFamily = FontFamily.Cursive)
    return PageInk(colors.paper, colors.outline, colors.accent, prose, handwriting)
}

/** Initial words on a restored or signed page never replay the writing effect. */
@Composable
internal fun handwrittenWord(
    word: String?,
    writable: Boolean,
    ink: PageInk,
) {
    val motion = Studio.motion
    var previous by remember { mutableStateOf(word) }
    val progress =
        remember(word, writable, motion) {
            val entered = writable && previous != word && word != null && !motion.reduced
            Animatable(if (entered) EMPTY else FULL)
        }
    LaunchedEffect(progress, motion) {
        previous = word
        if (progress.value < FULL) progress.animateTo(FULL, motion.pillIn.spec)
    }
    penStroke(word, writable, ink) { progress.value }
}

@Composable
internal fun penStroke(
    word: String?,
    writable: Boolean,
    ink: PageInk,
    progress: () -> Float,
) {
    val opacity = LocalInkOpacity.current
    BasicText(
        word.orEmpty(),
        style = ink.handwriting,
        modifier = Modifier.graphicsLayer { alpha = (if (writable) PENCIL else opacity()) * progress() },
    )
}

/** Only a signed projection starts the close. A failed hold leaves the live bank untouched. */
@Composable
internal fun closeDay(
    page: LedgerPage,
    words: PersistentList<String>,
    ink: PageInk,
    token: String?,
    finish: () -> Unit,
) {
    val motion = Studio.motion
    val bank = remember(page, token) { page.chipBank(token) }
    val latest by rememberUpdatedState(finish)
    val progress = remember(page.episode, page.number, motion) { Animatable(if (motion.reduced) FULL else EMPTY) }
    LaunchedEffect(progress, motion) {
        if (progress.value < FULL) progress.animateTo(FULL, motion.pillIn.spec)
        latest()
    }
    signedPaper(page, words, ink, bank) { progress.value }
}

@Composable
internal fun signedPaper(
    page: LedgerPage,
    words: PersistentList<String>,
    ink: PageInk,
    bank: WordBank?,
    progress: () -> Float,
) {
    val opacity = remember(progress) { { PENCIL + (FULL - PENCIL) * progress() } }
    pageColumn(ink) {
        CompositionLocalProvider(LocalInkOpacity provides opacity) {
            renderDayPage(page, words, ink, null)
        }
        if (bank != null) {
            val slide =
                Modifier.graphicsLayer {
                    translationY = size.height * progress()
                    alpha = FULL - progress()
                }
            renderWordBank(bank, ink, null, slide)
        }
    }
}

private val LocalInkOpacity = staticCompositionLocalOf<() -> Float> { { FULL } }

private const val EMPTY = 0f
private const val FULL = 1f
private const val PENCIL = 0.8f
