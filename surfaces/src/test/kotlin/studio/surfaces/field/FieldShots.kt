package studio.surfaces.field

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** The screen a scene stands on, with the words of a language. */
@Composable
internal fun fieldDesk(
    locale: String = "en",
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalStudioLexicon provides Words.of(locale)) {
        Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) { content() }
    }
}

/** 360 dp and tall, dark and light, at font 1.0 and 1.5. */
internal fun fieldShots(
    name: String,
    content: @Composable () -> Unit,
) {
    for (size in listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)) {
        for (dark in listOf(true, false)) {
            for (scale in listOf(PLAIN, ShotConfig.ACCESSIBLE_FONT)) {
                Shot.capture(name, size.copy(dark = dark, fontScale = scale)) {
                    StudioTheme(dark = dark, reduceMotion = true) { fieldDesk(content = content) }
                }
            }
        }
    }
}

private const val PLAIN = 1f
