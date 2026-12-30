package studio.surfaces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import studio.kernel.Lexicon
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** The words of the hearing in every language in which a title can be read. */
internal enum class HearingWords(
    tag: String,
) {
    HINGLISH("hi-Latn"),
    HINDI("hi"),
    ENGLISH("en"),
    ;

    val lexicon: Lexicon = Words.of(tag)
}

internal val hearingSizes = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)

/** 360 dp and tall, dark and light, normal and large letters. A list that is scrolled cuts its first row, which [Shot.matrix] would refuse. */
internal fun everyWay(
    name: String,
    words: HearingWords = HearingWords.ENGLISH,
    content: @Composable () -> Unit,
) {
    for (size in hearingSizes) {
        for (scale in listOf(NORMAL, ShotConfig.ACCESSIBLE_FONT)) {
            for (dark in listOf(true, false)) {
                val config = size.copy(dark = dark, fontScale = scale)
                Shot.capture(
                    name,
                    config,
                ) { StudioTheme(dark = dark, reduceMotion = true) { hearingDesk(words, content) } }
            }
        }
    }
}

private const val NORMAL = 1f

/** The dark of the room around a sheet of paper. */
@Composable
internal fun hearingDesk(
    words: HearingWords = HearingWords.ENGLISH,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalStudioLexicon provides words.lexicon) {
        Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) { content() }
    }
}
